package com.example.stock.core.domain.hedge.calc

import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.toInstant

/**
 * 手動現價什麼時候被期交所的價格取代（卡 3-6 追加，2026-11-21 使用者決定）。
 *
 * 期交所日行情的價格（結算價，沒有時是最後成交價）在該交易日一般交易時段收盤時產生（13:45，台灣時間）。
 * 手動現價是在這個時間點**之前**輸入的，就表示期交所已經有比它新的價格，手動現價失效。
 * 例：週六輸入夜盤價 79.2 → 週一 13:45 之後的結算價比它新 → 失效；
 * 週一晚上（夜盤）才輸入 → 週一的結算價比它舊 → 手動現價繼續使用。
 */
object ManualPriceExpiry {

    private val TAIPEI = UtcOffset(hours = 8)
    private val REGULAR_SESSION_CLOSE = LocalTime(13, 45)

    /** 該交易日一般交易時段收盤的時間點 */
    fun settlementTime(tradingDate: LocalDate): Instant =
        LocalDateTime(tradingDate, REGULAR_SESSION_CLOSE).toInstant(TAIPEI)

    /** 手動現價（輸入時間 [manualUpdatedAt]）是否已被 [quoteTradingDate] 的期交所價格取代 */
    fun isSuperseded(manualUpdatedAt: Instant, quoteTradingDate: LocalDate): Boolean =
        manualUpdatedAt < settlementTime(quoteTradingDate)
}
