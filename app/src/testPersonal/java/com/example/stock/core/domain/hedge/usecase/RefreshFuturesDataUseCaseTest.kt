package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.TaifexMarginTable
import com.example.stock.core.domain.hedge.model.TaifexMisProduct
import com.example.stock.core.domain.hedge.model.TaifexMisSession
import com.example.stock.core.domain.hedge.repository.FuturesMarginFetcher
import com.example.stock.core.domain.hedge.repository.FuturesMisFetcher
import com.example.stock.core.domain.hedge.repository.FuturesQuoteFetcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 雜項 24：期貨價格與原始保證金一起更新（週檢視頁按鈕、打開週檢視頁、首頁更新共用） */
class RefreshFuturesDataUseCaseTest {

    private val env = HedgeTestEnvironment()

    private fun sample(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("taifex/$name")).readBytes().toString(Charsets.UTF_8)

    private class FakeQuoteFetcher(val response: () -> String) : FuturesQuoteFetcher {
        var calls = 0
        override suspend fun fetchDailyReport(): String {
            calls++
            return response()
        }
    }

    private class FakeMarginFetcher(val response: (TaifexMarginTable) -> String) : FuturesMarginFetcher {
        var calls = 0
        override suspend fun fetch(table: TaifexMarginTable): String {
            calls++
            return response(table)
        }
    }

    private val quoteFetcher = FakeQuoteFetcher { sample("daily_market_report_fut.csv") }
    private val marginFetcher = FakeMarginFetcher { table ->
        when (table) {
            TaifexMarginTable.STOCK_FUTURES_ETF -> sample("margin_ssf_etf.json")
            TaifexMarginTable.INDEX_FUTURES -> sample("margin_index.json")
        }
    }
    // 雜項 24 第二段：這裡只測日行情與保證金，MIS 一律回「沒有資料」
    private val misFetcher = object : FuturesMisFetcher {
        override suspend fun fetchQuoteList(product: TaifexMisProduct, session: TaifexMisSession): String =
            """{"RtCode":"2","RtMsg":"","RtData":null}"""
    }
    private val refresh = RefreshFuturesDataUseCase(
        RefreshFuturesQuotesUseCase(env.positions, env.specs, quoteFetcher, env.futuresQuotes, env.clock, env.manualPrices),
        RefreshFuturesMarginsUseCase(env.specs, marginFetcher),
        RefreshFuturesIntradayUseCase(env.positions, env.specs, misFetcher, env.futuresQuotes, env.clock, env.manualPrices)
    )

    @Test
    fun `期貨價格和原始保證金一起更新`() = runTest {
        env.specs.specs.value = FuturesContractSpec.DEFAULTS.map { it.copy(quoteCode = it.code) }
        env.addOpenPosition(lots = 1L, contractCode = "SRF", contractMonth = "202612")
        env.clock.now = Instant.parse("2026-11-21T01:00:00Z")

        val result = refresh()

        assertEquals(listOf("SRF 202612"), result.futures.updated)
        assertFalse(result.margins.skipped)
        assertTrue(marginFetcher.calls > 0)
    }

    @Test
    fun `期貨價格 1 小時內抓過時 兩者都不送請求`() = runTest {
        env.specs.specs.value = FuturesContractSpec.DEFAULTS.map { it.copy(quoteCode = it.code) }
        env.addOpenPosition(lots = 1L, contractCode = "SRF", contractMonth = "202612")
        env.clock.now = Instant.parse("2026-11-21T01:00:00Z")
        refresh()
        val marginCalls = marginFetcher.calls

        env.clock.now = Instant.parse("2026-11-21T01:30:00Z")
        val second = refresh()

        assertTrue(second.futures.skippedAsFresh)
        assertTrue(second.margins.skipped)
        assertEquals(1, quoteFetcher.calls)
        assertEquals(marginCalls, marginFetcher.calls)
    }
}
