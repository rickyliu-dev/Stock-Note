package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesPositionValuation

/**
 * 期貨部位「已平倉」照年、月換頁（2026-12-25，換頁規則見 [HedgeMonthPaging]）：彙總一頁一年，明細一頁一個月。
 * 照平倉日期分，不照契約月份：損益是平倉那天實現的，1 月的契約在 12 月平倉就算 12 月。
 * 同一個契約月份跨年平倉時，兩年各算各的，所以要先挑出這一頁的部位，再用 [FuturesPositionGrouping] 彙總。
 */
object FuturesClosedPaging {

    /** 有平倉紀錄的月份 yyyyMM，新的在前、不重複；還沒平倉的不算 */
    fun months(valuations: List<FuturesPositionValuation>): List<String> =
        valuations.mapNotNull { closeMonth(it) }.distinct().sortedDescending()

    /** 這一頁的部位，保持原本順序 */
    fun rowsOf(valuations: List<FuturesPositionValuation>, page: HedgeMonthPage): List<FuturesPositionValuation> =
        valuations.filter { closeMonth(it) in page.months }

    private fun closeMonth(valuation: FuturesPositionValuation): String? =
        valuation.position.closeDate?.let { HedgeMonthPaging.monthOf(it) }
}
