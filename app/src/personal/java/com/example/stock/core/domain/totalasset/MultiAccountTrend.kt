package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.model.AssetSnapshot
import com.example.stock.core.domain.repository.AssetHistoryRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

/**
 * 多帳戶整體走勢（2026-12-18）：把幾個帳戶首頁的資產走勢（股票現值＋現金，不含期貨）一天一天加起來。
 * 和整體資產不同：這裡用的是各帳戶已經存好（含補回）的每日紀錄，所以有以前的歷史；不含期貨和負債。
 */
object MultiAccountTrendCalculator {

    /**
     * 合併成一條走勢，由舊到新；accountId 是 0（不屬於任何一個帳戶）。
     *
     * - 日期取所有帳戶紀錄的聯集
     * - 某帳戶那天沒有紀錄：用它前一筆紀錄的值（中間漏存的日子不會掉下去）
     * - 某帳戶還沒有第一筆紀錄的日子：當 0（帳戶還沒開始）
     * - 投入本金：任一個算進來的帳戶那天沒有本金資料（v28 以前的舊紀錄）就是 null，累積損益模式會略過那天
     */
    fun combine(perAccount: List<List<AssetSnapshot>>): List<AssetSnapshot> {
        val sorted = perAccount.map { list -> list.sortedBy { it.date } }.filter { it.isNotEmpty() }
        val dates = sorted.flatMap { list -> list.map { it.date } }.toSortedSet()
        val cursors = IntArray(sorted.size) { -1 }
        return dates.map { date ->
            var total = 0.0
            var cash = 0.0
            var invested: Double? = 0.0
            sorted.forEachIndexed { index, list ->
                while (cursors[index] + 1 < list.size && list[cursors[index] + 1].date <= date) cursors[index]++
                val latest = cursors[index].takeIf { it >= 0 }?.let(list::get) ?: return@forEachIndexed
                total += latest.totalAssets
                cash += latest.cashBalance
                invested = latest.investedCapital?.let { value -> invested?.plus(value) }
            }
            AssetSnapshot(accountId = 0L, date = date, totalAssets = total, cashBalance = cash, investedCapital = invested)
        }
    }
}

/** 讀選的帳戶的資產走勢，合併成一條（2026-12-18） */
class ObserveMultiAccountTrendUseCase @Inject constructor(
    private val assetHistoryRepository: AssetHistoryRepository
) {
    operator fun invoke(accountIds: Set<Long>): Flow<List<AssetSnapshot>> {
        if (accountIds.isEmpty()) return flowOf(emptyList())
        return combine(accountIds.sorted().map { assetHistoryRepository.snapshots(it) }) { lists ->
            MultiAccountTrendCalculator.combine(lists.toList())
        }
    }
}
