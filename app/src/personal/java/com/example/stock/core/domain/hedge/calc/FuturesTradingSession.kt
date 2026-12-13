package com.example.stock.core.domain.hedge.calc

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime

/**
 * 期貨現在有沒有在交易（雜項 24 第二段，台灣時間）：決定要不要每分鐘輪詢 MIS。
 * - 日盤：週一到週五 08:45–13:45。
 * - 夜盤：週一到週五 15:00–24:00，以及週二到週六 00:00–05:00。
 * 不處理國定假日（休市時 MIS 回的價格不會變，多抓幾次不影響結果）。
 */
object FuturesTradingSession {

    private val DAY_OPEN = LocalTime(8, 45)
    private val DAY_CLOSE = LocalTime(13, 45)
    private val NIGHT_OPEN = LocalTime(15, 0)
    private val NIGHT_CLOSE = LocalTime(5, 0)

    /**
     * 現在是不是日盤交易時間（雜項 28）。日盤以外（收盤後、夜盤、週末）券商用日盤結算價算損益，
     * App 也照做，不用夜盤的成交價。
     */
    fun isDaySession(now: LocalDateTime): Boolean {
        val day = now.dayOfWeek
        val weekday = day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY
        return weekday && now.time >= DAY_OPEN && now.time < DAY_CLOSE
    }

    fun isTrading(now: LocalDateTime): Boolean {
        val time = now.time
        val day = now.dayOfWeek
        val weekday = day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY
        return when {
            weekday && time >= DAY_OPEN && time <= DAY_CLOSE -> true
            weekday && time >= NIGHT_OPEN -> true
            // 過了午夜的夜盤：前一天是週一到週五
            time < NIGHT_CLOSE && day != DayOfWeek.SUNDAY && day != DayOfWeek.MONDAY -> true
            else -> false
        }
    }
}
