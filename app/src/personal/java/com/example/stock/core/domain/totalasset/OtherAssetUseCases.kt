package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.HedgeClock
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate

/**
 * 新增或修改一項其他資產（2026-12-24）；不合理時丟 [HedgeInputException]，訊息直接顯示在對話框。
 *
 * 修改金額從今天起算，之前的日子不動。新增當天再改是更正打錯的數字，直接換掉第一筆，不會變成一天的漲跌。
 */
class SaveOtherAssetUseCase @Inject constructor(
    private val repository: OtherAssetRepository,
    private val clock: HedgeClock
) {
    /**
     * @param id 要修改的項目；新增時 null
     * @param isCash 「這是現金」：增減算出入金；修改時改勾選，以前的日子也照新的算
     * @param startDate 從哪天開始算，只有新增時用
     */
    suspend operator fun invoke(id: Long?, name: String, amount: Long, startDate: LocalDate, isCash: Boolean) {
        val today = clock.today()
        val trimmed = name.trim()
        if (trimmed.isEmpty()) throw HedgeInputException("請填名稱")
        if (amount < 0L) throw HedgeInputException("金額不能是負的")
        if (amount > TotalAssetHistory.MAX_AMOUNT) throw HedgeInputException("金額太大，請確認有沒有多打 0")
        val active = repository.observeAll().first().filter { it.isActive }
        if (active.any { it.id != id && it.name.equals(trimmed, ignoreCase = true) }) {
            throw HedgeInputException("已經有「$trimmed」了")
        }
        if (id == null) {
            if (startDate > today) throw HedgeInputException("開始日不能在今天以後")
            repository.add(trimmed, isCash, createdOn = today, first = OtherAssetValue(startDate, amount))
            return
        }
        val current = active.firstOrNull { it.id == id } ?: throw HedgeInputException("這個項目已經刪掉了")
        val value = when {
            amount == current.latest.amount -> null
            current.createdOn == today -> OtherAssetValue(current.startDate, amount)
            else -> OtherAssetValue(today, amount)
        }
        repository.update(id, trimmed, isCash, value)
    }
}

/**
 * 刪除一項其他資產（2026-12-24）。
 * 一般從今天起不算，過去的日子不變，也不算虧損；[invoke] 的 includePast 是連過去一起刪（加錯的時候用）。
 */
class DeleteOtherAssetUseCase @Inject constructor(
    private val repository: OtherAssetRepository,
    private val clock: HedgeClock
) {
    suspend operator fun invoke(id: Long, includePast: Boolean) {
        val asset = repository.observeAll().first().firstOrNull { it.id == id && it.isActive } ?: return
        val today = clock.today()
        // 今天才開始算的，從今天起不算就等於沒加過
        if (includePast || asset.startDate >= today) repository.deleteWithHistory(id) else repository.stopCounting(id, today)
    }
}
