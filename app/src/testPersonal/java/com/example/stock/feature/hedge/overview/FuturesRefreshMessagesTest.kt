package com.example.stock.feature.hedge.overview

import com.example.stock.core.domain.hedge.model.FuturesDataRefreshResult
import com.example.stock.core.domain.hedge.model.FuturesIntradayRefreshResult
import com.example.stock.core.domain.hedge.model.FuturesMarginRefreshResult
import com.example.stock.core.domain.hedge.model.FuturesQuoteRefreshResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 雜項 27：期交所即時行情抓不到時，日行情沒失敗就是灰字提示，不是紅字錯誤 */
class FuturesRefreshMessagesTest {

    private val misError = "抓不到期交所即時行情：HTTP 520"

    private fun result(
        daily: FuturesQuoteRefreshResult = FuturesQuoteRefreshResult(updated = emptyList(), failed = emptyList()),
        intraday: FuturesIntradayRefreshResult = FuturesIntradayRefreshResult(),
        margins: FuturesMarginRefreshResult = FuturesMarginRefreshResult()
    ) = FuturesRefreshMessages.of(FuturesDataRefreshResult(futures = daily, margins = margins, intraday = intraday))

    @Test
    fun `只有 MIS 失敗 日行情 1 小時內抓過 灰字提示先用日行情`() {
        val messages = result(
            daily = FuturesQuoteRefreshResult(updated = emptyList(), failed = emptyList(), skippedAsFresh = true),
            intraday = FuturesIntradayRefreshResult(error = misError)
        )

        assertNull(messages.error)
        assertEquals("即時行情暫時抓不到（HTTP 520），期貨價格先用期交所日行情（收盤價）。", messages.notice)
    }

    @Test
    fun `只有 MIS 失敗 日行情這次有更新 也是灰字提示`() {
        val messages = result(
            daily = FuturesQuoteRefreshResult(updated = listOf("SRF 202612"), failed = emptyList()),
            intraday = FuturesIntradayRefreshResult(error = misError)
        )

        assertNull(messages.error)
        assertTrue(messages.notice!!.contains("先用期交所日行情"))
    }

    @Test
    fun `MIS 與日行情都失敗 紅字列出兩個原因 沒有提示`() {
        val messages = result(
            daily = FuturesQuoteRefreshResult(updated = emptyList(), failed = emptyList(), error = "抓不到期交所日行情：HTTP 500"),
            intraday = FuturesIntradayRefreshResult(error = misError)
        )

        assertEquals("抓不到期交所日行情：HTTP 500\n$misError", messages.error)
        assertNull(messages.notice)
    }

    @Test
    fun `日行情失敗但 MIS 有更新 不顯示錯誤也不提示`() {
        val messages = result(
            daily = FuturesQuoteRefreshResult(updated = emptyList(), failed = emptyList(), error = "抓不到期交所日行情：HTTP 500"),
            intraday = FuturesIntradayRefreshResult(updated = listOf("SRF 202612"))
        )

        assertNull(messages.error)
        assertNull(messages.notice)
    }

    @Test
    fun `保證金表錯誤照舊是紅字`() {
        assertEquals("抓不到保證金表", result(margins = FuturesMarginRefreshResult(error = "抓不到保證金表")).error)
    }

    @Test
    fun `都正常 沒有錯誤也沒有提示`() {
        val messages = result()

        assertNull(messages.error)
        assertNull(messages.notice)
    }
}
