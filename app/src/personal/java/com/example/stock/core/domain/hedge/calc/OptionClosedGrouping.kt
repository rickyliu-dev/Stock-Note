package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadRow

/**
 * 已平倉價差的彙總（2026-12-16，和期貨已平倉一樣可以切彙總／明細）：照結算月份分組，合計組數與已實現損益。
 * 結算月份用結算日；沒填結算日的舊紀錄用出場日。月份新的在前，組內保持原本順序。
 */
object OptionClosedGrouping {

    /** 結算月份，格式 yyyyMM（和期貨契約月份一樣，畫面用 HedgeFormat.contractMonth 顯示） */
    fun settlementMonth(spread: OptionSpread): String {
        val date = spread.expiryDate ?: spread.closeDate ?: spread.openDate
        return date.year.toString().padStart(4, '0') + date.monthNumber.toString().padStart(2, '0')
    }

    fun group(rows: List<OptionSpreadRow>): List<OptionClosedMonthGroup> =
        rows.groupBy { settlementMonth(it.spread) }
            .map { (month, members) ->
                OptionClosedMonthGroup(
                    month = month,
                    rows = members,
                    sets = members.sumOf { it.spread.sets },
                    realizedPnl = totalPnl(members)
                )
            }
            .sortedByDescending { it.month }

    /** 已實現損益合計；還沒填損益的當 0 */
    fun totalPnl(rows: List<OptionSpreadRow>): Long = rows.sumOf { it.spread.realizedPnl ?: 0L }
}

/**
 * 已平倉的一個結算月份。
 *
 * @param month yyyyMM
 * @param sets 這個月份的組數合計
 * @param realizedPnl 這個月份的已實現損益合計
 */
data class OptionClosedMonthGroup(
    val month: String,
    val rows: List<OptionSpreadRow>,
    val sets: Long,
    val realizedPnl: Long
)
