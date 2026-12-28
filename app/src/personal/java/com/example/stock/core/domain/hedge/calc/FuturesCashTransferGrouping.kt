package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.FuturesCashTransferRow

/**
 * 期貨出入金照月份分組（2026-12-28），入金和出金分開合計。
 * 月份新的在前，同月份保持原本順序（日期新的在前）。換頁看 [HedgeMonthPaging]。
 */
object FuturesCashTransferGrouping {

    fun group(rows: List<FuturesCashTransferRow>): List<FuturesCashTransferMonthGroup> =
        rows.groupBy { HedgeMonthPaging.monthOf(it.transfer.date) }
            .map { (month, members) ->
                FuturesCashTransferMonthGroup(
                    month = month,
                    rows = members,
                    deposit = total(members, FuturesCashTransferDirection.DEPOSIT),
                    withdraw = total(members, FuturesCashTransferDirection.WITHDRAW)
                )
            }
            .sortedByDescending { it.month }

    private fun total(rows: List<FuturesCashTransferRow>, direction: FuturesCashTransferDirection): Long =
        rows.filter { it.transfer.direction == direction }.sumOf { it.transfer.amount }
}

/**
 * 期貨出入金的一個月份。
 *
 * @param month yyyyMM
 * @param deposit 這個月的期貨入金合計
 * @param withdraw 這個月的期貨出金合計（空單取利含轉進獎勵帳戶的部分）
 */
data class FuturesCashTransferMonthGroup(
    val month: String,
    val rows: List<FuturesCashTransferRow>,
    val deposit: Long,
    val withdraw: Long
)
