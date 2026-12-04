package com.example.stock.core.domain.quote

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime

/** 首頁輪詢的間隔。純函式 */
object QuotePolling {
    val INTERVAL: Duration = 10.seconds

    /** MIS 失敗（可能被擋）時放慢 */
    val FAILED_INTERVAL: Duration = 30.seconds

    /** MIS 的日期不是今天（休市或還沒換日）：不直接停，隔久一點再試 */
    val NOT_TODAY_INTERVAL: Duration = 5.minutes

    /** 盤外不打 MIS，只定時看看開盤了沒 */
    val CLOSED_INTERVAL: Duration = 30.seconds

    /** 這次輪詢之後要等多久。misDate 是 null 代表 MIS 失敗 */
    fun nextDelay(now: LocalDateTime, misDate: LocalDate?): Duration = when {
        !TwTradingSession.isOpen(now) -> CLOSED_INTERVAL
        misDate == null -> FAILED_INTERVAL
        misDate != now.date -> NOT_TODAY_INTERVAL
        else -> INTERVAL
    }
}
