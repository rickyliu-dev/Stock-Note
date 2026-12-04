package com.example.stock.core.domain.quote

import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

/** 2026-11-30 是星期一 */
class QuotePollingTest {

    private val open = LocalDateTime.parse("2026-11-30T10:00")
    private val today = LocalDate(2026, 11, 30)

    @Test
    fun `盤中 MIS 日期是今天 每 10 秒`() {
        assertEquals(10.seconds, QuotePolling.nextDelay(open, today))
    }

    @Test
    fun `MIS 日期不是今天 停止 10 秒輪詢 隔 5 分鐘再試`() {
        assertEquals(5.minutes, QuotePolling.nextDelay(open, LocalDate(2026, 11, 27)))
    }

    @Test
    fun `MIS 失敗時放慢到 30 秒`() {
        assertEquals(30.seconds, QuotePolling.nextDelay(open, null))
    }

    @Test
    fun `盤外與週末只等待`() {
        listOf("2026-11-30T08:59", "2026-11-30T13:35", "2026-11-29T10:00").forEach {
            assertEquals(QuotePolling.CLOSED_INTERVAL, QuotePolling.nextDelay(LocalDateTime.parse(it), today))
        }
    }
}
