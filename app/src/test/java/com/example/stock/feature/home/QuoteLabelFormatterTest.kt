package com.example.stock.feature.home

import com.example.stock.core.domain.quote.QuoteOrigin
import com.example.stock.core.domain.quote.QuoteSource
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QuoteLabelFormatterTest {

    private val today = LocalDate(2026, 12, 1)

    private fun label(source: QuoteSource, date: LocalDate? = today, time: String? = "10:00:05", isTrial: Boolean = false) =
        QuoteLabelFormatter.format(99.0, QuoteOrigin(99.0, source, date, time, isTrial), today)

    @Test
    fun `今天的盤中報價顯示來源與時間`() {
        assertEquals("成交 10:00:05", label(QuoteSource.TRADE))
        assertEquals("最後成交 10:00:05", label(QuoteSource.LAST_TRADE))
        assertEquals("買賣中價 10:00:05", label(QuoteSource.MID))
        assertEquals("昨收 10:00:05", label(QuoteSource.PREVIOUS_CLOSE))
    }

    @Test
    fun `不是今天的資料補上日期`() {
        assertEquals("最後成交 11/30 13:30:00", label(QuoteSource.LAST_TRADE, LocalDate(2026, 11, 30), "13:30:00"))
    }

    @Test
    fun `收盤顯示日期 Yahoo 與前次價格沒有時間`() {
        assertEquals("收盤 12/01", label(QuoteSource.CLOSE, time = null))
        assertEquals("Yahoo", label(QuoteSource.FALLBACK, null, null))
        assertEquals("前次價格", label(QuoteSource.KEPT, null, null))
    }

    @Test
    fun `試撮標在最前面`() {
        assertEquals("試撮・最後成交 09:00:04", label(QuoteSource.LAST_TRADE, time = "09:00:04", isTrial = true))
        assertEquals("試撮・前次價格", label(QuoteSource.KEPT, null, null, isTrial = true))
    }

    @Test
    fun `不知道來源或價格對不上時是前次價格 沒有價格不標`() {
        assertEquals("前次價格", QuoteLabelFormatter.format(99.0, null, today))
        assertEquals("前次價格", QuoteLabelFormatter.format(98.0, QuoteOrigin(99.0, QuoteSource.TRADE), today))
        assertNull(QuoteLabelFormatter.format(0.0, null, today))
    }
}
