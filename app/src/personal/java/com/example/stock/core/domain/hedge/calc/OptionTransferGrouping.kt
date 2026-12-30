package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer

/**
 * 可花紀錄照月份分組（2026-12-23，和已平倉一樣可以切彙總／明細）。
 * 月份新的在前，同月份保持原本順序（日期新的在前）。換頁看 [HedgeMonthPaging]。
 */
object OptionTransferGrouping {

    fun group(transfers: List<OptionIncomeTransfer>): List<OptionTransferMonthGroup> =
        transfers.groupBy { HedgeMonthPaging.monthOf(it.date) }
            .map { (month, members) ->
                OptionTransferMonthGroup(
                    month = month,
                    transfers = members,
                    spend = members.sumOf { it.amount }
                )
            }
            .sortedByDescending { it.month }
}

/**
 * 可花紀錄的一個月份。
 *
 * @param month yyyyMM
 * @param spend 這個月記的可花合計
 */
data class OptionTransferMonthGroup(
    val month: String,
    val transfers: List<OptionIncomeTransfer>,
    val spend: Long
)
