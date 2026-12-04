package com.example.stock.core.domain.asset

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.datetime.DatePeriod

/** 找出要補快照的日期（卡 A3） */
object MissingSnapshotDates {

    /** 後端從這天開始有收盤；更早的日子沒有交易日檔，用週一～週五代替，市值退回平均成本 */
    val FIRST_MARKET_DATE = LocalDate(2020, 1, 2)

    /**
     * @param tradingDays 交易日（可含範圍外的日子，會被過濾）
     * @param from 帳戶第一筆交易日
     * @param to 後端最新收盤日
     * @param existing 已經有快照的日期（ISO 字串），不覆蓋
     * @param limit 最多幾天；null 代表不設上限
     * @return 由舊到新
     */
    fun find(
        tradingDays: Collection<LocalDate>,
        from: LocalDate,
        to: LocalDate,
        existing: Set<String>,
        limit: Int?
    ): List<LocalDate> {
        val missing = tradingDays.asSequence()
            .filter { it in from..to }
            .distinct()
            .sorted()
            .filter { it.toString() !in existing }
        return (if (limit != null) missing.take(limit) else missing).toList()
    }

    /** 某年的週一～週五（後端沒有交易日檔的年份使用） */
    fun weekdays(year: Int): List<LocalDate> {
        val days = mutableListOf<LocalDate>()
        var day = LocalDate(year, 1, 1)
        while (day.year == year) {
            if (day.dayOfWeek != DayOfWeek.SATURDAY && day.dayOfWeek != DayOfWeek.SUNDAY) days += day
            day = day.plus(DatePeriod(days = 1))
        }
        return days
    }
}
