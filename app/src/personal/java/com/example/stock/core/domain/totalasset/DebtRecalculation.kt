package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.debt.DebtCalculator
import com.example.stock.core.domain.debt.DebtRecord
import kotlinx.datetime.LocalDate

/**
 * 「重算負債」裡會改到的一天（2026-12-24）。
 *
 * @param total 那天的資產合計（含其他資產），不會改，只用來算前後的淨值
 * @param before 現在存的負債
 * @param after 用現在的負債紀錄算出那天的負債
 */
data class DebtRecalculationDay(
    val date: LocalDate,
    val total: Long,
    val before: Long,
    val after: Long
) {
    val netBefore: Long get() = total - before
    val netAfter: Long get() = total - after
}

/**
 * 過去紀錄的「重算負債」（2026-12-24 Ricky：負債到今天才加完，之前每天存下的負債太少），純計算。
 *
 * 每日紀錄平常把當天的負債存成固定的數字，之後改負債紀錄不會改到過去。
 * 這裡是他自己按了才做：用現在的負債紀錄算出每一天該有的負債，確認後把新的數字存回去，之後一樣不會自己變。
 */
object DebtRecalculation {

    /**
     * 會改到的日子，由舊到新；算出來和現在存的一樣就不列。
     * 今天不列（打開整體資產頁、改負債時本來就會重存）；沒存負債的舊紀錄也不列（顯示時已經用負債紀錄推回）。
     *
     * @param recorded App 自動存的紀錄，負債要是資料庫裡的原值（還沒用 fillMissingDebt 補）
     * @param from 從哪天開始算（含）
     */
    fun plan(
        recorded: List<TotalAssetSnapshot>,
        records: List<DebtRecord>,
        from: LocalDate,
        today: LocalDate
    ): List<DebtRecalculationDay> =
        recorded
            .filter { !it.manual && it.date >= from && it.date < today }
            .sortedBy { it.date }
            .mapNotNull { snapshot ->
                val before = snapshot.debt ?: return@mapNotNull null
                val after = DebtCalculator.totalDebt(records, snapshot.date)
                if (after == before) null else DebtRecalculationDay(snapshot.date, snapshot.total, before, after)
            }

    /** 預設從哪天開始：今天以前的第一筆自動紀錄；沒有時 null（沒有東西可以重算） */
    fun defaultStart(recordedDates: Collection<LocalDate>, today: LocalDate): LocalDate? =
        recordedDates.filter { it < today }.minOrNull()

    /**
     * 借款日或撥款日在 [from] 之後的負債，由早到晚：那天以前算 0。
     * 新增負債時日期預設是當天，忘了改成真正的借款日就會算太少，所以畫面要列出來提醒。只補擔保品、沒有借款的質押不列。
     */
    fun startingAfter(records: List<DebtRecord>, from: LocalDate, today: LocalDate): List<DebtRecord> =
        records.filter { !(it.isCollateralOnly && it.principalChanges.isEmpty()) && it.startDate > from && it.startDate <= today }.sortedBy { it.startDate }
}
