package com.example.stock.core.domain.quote

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone

/** 台股交易時段（台北時間），和 TwMarketHours 相同：09:00～13:35。不處理國定假日，休市由 MIS 的日期判斷 */
object TwTradingSession {
    val ZONE: TimeZone = TimeZone.of("Asia/Taipei")
    private val OPEN = LocalTime(9, 0)
    private val CLOSE = LocalTime(13, 35)

    fun isWeekday(now: LocalDateTime): Boolean =
        now.dayOfWeek != DayOfWeek.SATURDAY && now.dayOfWeek != DayOfWeek.SUNDAY

    fun isOpen(now: LocalDateTime): Boolean = isWeekday(now) && now.time >= OPEN && now.time < CLOSE

    /** 平日而且已過開盤時間（包含收盤後）：今天可能有新的價格 */
    fun hasStartedToday(now: LocalDateTime): Boolean = isWeekday(now) && now.time >= OPEN
}
