package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.ClosePrefill
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesQuote
import com.example.stock.core.domain.hedge.model.FuturesSide
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 雜項 21：202611 的預估結算日是 2026-11-18（第三個星期三） */
class ExpiredPositionDetectorTest {

    private fun position(
        month: String = "202611",
        openDate: LocalDate = LocalDate(2026, 11, 2),
        closeDate: LocalDate? = null
    ) = FuturesPosition(
        id = 1L,
        contractCode = "SRF",
        contractMonth = month,
        side = FuturesSide.SHORT,
        lots = 1L,
        openDate = openDate,
        openPriceTimes100 = 10_250L,
        closeDate = closeDate,
        closePriceTimes100 = closeDate?.let { 9_600L }
    )

    private fun quote(month: String = "202611", priceTimes100: Long = 9_605L) = FuturesQuote(
        contractCode = "SRF",
        contractMonth = month,
        priceTimes100 = priceTimes100,
        isSettlement = true,
        tradingDate = LocalDate(2026, 11, 18),
        fetchedAt = Instant.parse("2026-11-18T10:00:00Z")
    )

    @Test
    fun `結算日當天不算過期`() {
        assertFalse(ExpiredPositionDetector.isExpired(position(), LocalDate(2026, 11, 18)))
    }

    @Test
    fun `結算日隔天起算過期`() {
        assertTrue(ExpiredPositionDetector.isExpired(position(), LocalDate(2026, 11, 19)))
    }

    @Test
    fun `已平倉的過期月份部位不列入`() {
        val positions = listOf(position(closeDate = LocalDate(2026, 11, 18)), position(month = "202612"))

        assertEquals(emptyList<FuturesPosition>(), ExpiredPositionDetector.expired(positions, LocalDate(2026, 11, 19)))
    }

    @Test
    fun `月份格式不對時不算過期`() {
        assertFalse(ExpiredPositionDetector.isExpiredMonth("2026-11", LocalDate(2027, 1, 1)))
    }

    @Test
    fun `平倉預設值 過期部位帶結算日與最後抓到的期交所價格`() {
        val prefill = ExpiredPositionDetector.closePrefill(position(), LocalDate(2026, 12, 6), quote())

        assertEquals(ClosePrefill(LocalDate(2026, 11, 18), 9_605L, isExpired = true), prefill)
    }

    @Test
    fun `平倉預設值 過期但沒抓過價格時出場價空白`() {
        val prefill = ExpiredPositionDetector.closePrefill(position(), LocalDate(2026, 12, 6), quote = null)

        assertEquals(ClosePrefill(LocalDate(2026, 11, 18), null, isExpired = true), prefill)
    }

    @Test
    fun `平倉預設值 沒過期的部位帶今天且不帶價格`() {
        val prefill = ExpiredPositionDetector.closePrefill(position(month = "202612"), LocalDate(2026, 12, 6), quote("202612"))

        assertEquals(ClosePrefill(LocalDate(2026, 12, 6), null, isExpired = false), prefill)
    }

    @Test
    fun `平倉預設日期不早於進場日`() {
        // 進場日在結算日之後（資料輸入錯誤的情況）：出場日改帶進場日
        val prefill = ExpiredPositionDetector.closePrefill(
            position(openDate = LocalDate(2026, 11, 20)), LocalDate(2026, 12, 6), quote()
        )

        assertEquals(LocalDate(2026, 11, 20), prefill.date)
    }
}
