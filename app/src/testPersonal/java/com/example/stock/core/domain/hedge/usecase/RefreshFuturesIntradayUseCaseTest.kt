package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesManualPrice
import com.example.stock.core.domain.hedge.model.TaifexMisProduct
import com.example.stock.core.domain.hedge.model.TaifexMisSession
import com.example.stock.core.domain.hedge.repository.FuturesMisFetcher
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 雜項 24 第二段：期交所 MIS 盤中／夜盤價格（樣本是 2026-12-07 21:26 實測） */
class RefreshFuturesIntradayUseCaseTest {

    private val env = HedgeTestEnvironment().apply {
        clock.today = LocalDate(2026, 12, 7)
        clock.now = Instant.parse("2026-12-07T13:30:00Z") // 台灣 21:30
        specs.specs.value = FuturesContractSpec.DEFAULTS.map { it.copy(quoteCode = it.code) }
    }

    private fun sample(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource("taifex/$name")).readBytes().toString(Charsets.UTF_8)

    /** 有樣本的商品（TXF、NYF）回樣本；小台、微台回空清單（RtCode 2）；nightFails 時夜盤丟例外 */
    private class FakeMisFetcher(
        val sample: (String) -> String,
        var nightFails: Boolean = false,
        var allFail: Boolean = false
    ) : FuturesMisFetcher {
        val calls = mutableListOf<Pair<String, TaifexMisSession>>()
        override suspend fun fetchQuoteList(product: TaifexMisProduct, session: TaifexMisSession): String {
            calls += product.cid to session
            if (allFail || (nightFails && session == TaifexMisSession.NIGHT)) throw IOException("HTTP 503")
            val mt = if (session == TaifexMisSession.DAY) "mt0" else "mt1"
            return when (product.cid) {
                "TXF", "NYF" -> sample("mis_${mt}_${product.cid}_20261207.json")
                else -> """{"RtCode":"2","RtMsg":"","RtData":null}"""
            }
        }
    }

    private val fetcher = FakeMisFetcher(::sample)
    private val refresh = RefreshFuturesIntradayUseCase(env.positions, env.specs, fetcher, env.futuresQuotes, env.clock, env.manualPrices)

    private suspend fun saved() = env.futuresQuotes.quotes.value.associateBy { it.contractCode to it.contractMonth }

    @Test
    fun `日盤與夜盤取時間最新的 有部位的月份與近月都寫入`() = runTest {
        env.addOpenPosition(lots = 2L, contractCode = "SRF", contractMonth = "202612")
        env.addOpenPosition(lots = 1L, contractCode = "TX", contractMonth = "202701", openPriceTimes100 = 4_000_000L)

        val result = refresh()

        val quotes = saved()
        // SRF 用 NYF 代替；夜盤 21:24 的成交價比日盤結算價新
        assertEquals(9_110L, quotes.getValue("SRF" to "202612").priceTimes100)
        assertFalse(quotes.getValue("SRF" to "202612").isSettlement)
        // 大台：有部位的 202701 ＋ 近月 202612
        assertEquals(3_872_300L, quotes.getValue("TX" to "202612").priceTimes100)
        assertTrue(("TX" to "202701") in quotes)
        assertTrue(result.updated.containsAll(listOf("SRF 202612", "TX 202612", "TX 202701")))
        // 小台、微台 MIS 沒資料：列為抓不到，不寫入
        assertEquals(listOf("TMF", "MTX").sorted(), result.failed.sorted())
    }

    @Test
    fun `夜盤抓不到時用日盤結算價 並清除比它舊的手動現價`() = runTest {
        fetcher.nightFails = true
        env.addOpenPosition(lots = 2L, contractCode = "SRF", contractMonth = "202612")
        // 12/7 早上輸入的手動現價，比 12/7 13:45 的結算價舊
        env.manualPrices.upsert(FuturesManualPrice("SRF", "202612", 9_500L, Instant.parse("2026-12-07T01:00:00Z")))

        refresh()

        val srf = saved().getValue("SRF" to "202612")
        assertEquals(9_160L, srf.priceTimes100)
        assertTrue(srf.isSettlement)
        assertTrue(env.manualPrices.observeAll().first().isEmpty())
    }

    @Test
    fun `盤中成交價不清除手動現價`() = runTest {
        env.addOpenPosition(lots = 2L, contractCode = "SRF", contractMonth = "202612")
        env.manualPrices.upsert(FuturesManualPrice("SRF", "202612", 9_500L, Instant.parse("2026-12-07T01:00:00Z")))

        refresh() // 夜盤成交價較新，寫入的是成交價，不是結算價

        assertEquals(1, env.manualPrices.observeAll().first().size)
    }

    @Test
    fun `全部抓不到時回報原因 不寫入`() = runTest {
        fetcher.allFail = true
        env.addOpenPosition(lots = 2L, contractCode = "SRF", contractMonth = "202612")

        val result = refresh()

        assertNotNull(result.error)
        assertTrue(env.futuresQuotes.quotes.value.isEmpty())
    }

    @Test
    fun `已過結算日的部位月份不寫入`() = runTest {
        env.addOpenPosition(lots = 1L, contractCode = "SRF", contractMonth = "202611")

        val result = refresh()

        assertFalse(("SRF" to "202611") in saved())
        assertFalse(result.failed.contains("SRF 202611"))
    }
}
