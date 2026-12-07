package com.example.stock.core.domain.hedge.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 雜項 24：按鈕更新的提示用合併後的結果 */
class FuturesDataRefreshResultTest {

    private val dailySkipped = FuturesQuoteRefreshResult(updated = emptyList(), failed = emptyList(), skippedAsFresh = true)

    @Test
    fun `日行情 1 小時內抓過 但 MIS 有更新時 不算已更新過`() {
        val result = FuturesDataRefreshResult(
            futures = dailySkipped,
            margins = FuturesMarginRefreshResult(skipped = true),
            intraday = FuturesIntradayRefreshResult(updated = listOf("SRF 202612", "TX 202612"))
        )

        val merged = result.mergedFutures()

        assertFalse(merged.skippedAsFresh)
        assertEquals(listOf("SRF 202612", "TX 202612"), merged.updated)
    }

    @Test
    fun `兩邊都沒更新時 仍顯示 1 小時內已更新過`() {
        val result = FuturesDataRefreshResult(dailySkipped, FuturesMarginRefreshResult(skipped = true))

        assertTrue(result.mergedFutures().skippedAsFresh)
    }

    @Test
    fun `MIS 抓到的月份不算日行情抓不到`() {
        val result = FuturesDataRefreshResult(
            futures = FuturesQuoteRefreshResult(updated = emptyList(), failed = listOf("SRF 202612", "TX 202701")),
            margins = FuturesMarginRefreshResult(),
            intraday = FuturesIntradayRefreshResult(updated = listOf("SRF 202612"))
        )

        assertEquals(listOf("TX 202701"), result.mergedFutures().failed)
    }
}
