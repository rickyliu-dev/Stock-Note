package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind

/**
 * 可花／買回紀錄照月份分組（2026-12-23，和已平倉一樣可以切彙總／明細），可花和買回現貨分開合計。
 * 月份新的在前，同月份保持原本順序（日期新的在前）。換頁看 [HedgeMonthPaging]。
 */
object OptionTransferGrouping {

    fun group(transfers: List<OptionIncomeTransfer>): List<OptionTransferMonthGroup> =
        transfers.groupBy { HedgeMonthPaging.monthOf(it.date) }
            .map { (month, members) ->
                OptionTransferMonthGroup(
                    month = month,
                    transfers = members,
                    spend = total(members, OptionIncomeTransferKind.SPEND),
                    buyBack = total(members, OptionIncomeTransferKind.BUY_BACK)
                )
            }
            .sortedByDescending { it.month }

    private fun total(transfers: List<OptionIncomeTransfer>, kind: OptionIncomeTransferKind): Long =
        transfers.filter { it.kind == kind }.sumOf { it.amount }
}

/**
 * 可花／買回紀錄的一個月份。
 *
 * @param month yyyyMM
 * @param spend 這個月記的可花合計
 * @param buyBack 這個月記的買回現貨合計
 */
data class OptionTransferMonthGroup(
    val month: String,
    val transfers: List<OptionIncomeTransfer>,
    val spend: Long,
    val buyBack: Long
)
