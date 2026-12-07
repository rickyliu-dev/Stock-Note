package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.HedgeDisplayRounding
import com.example.stock.core.domain.hedge.calc.ManualPriceExpiry
import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesPriceSource
import com.example.stock.core.domain.hedge.model.FuturesQuote
import com.example.stock.core.domain.hedge.repository.FuturesQuoteFetcher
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

/** 卡 3-6：從期交所日行情更新期貨價格，並接上現價取用順序 */
class RefreshFuturesQuotesUseCaseTest {

    private val env = HedgeTestEnvironment()
    private val sample: String =
        requireNotNull(javaClass.classLoader?.getResource("taifex/daily_market_report_fut.csv")).readBytes().toString(Charsets.UTF_8)

    private class FakeFetcher(var response: () -> String) : FuturesQuoteFetcher {
        var calls = 0
        override suspend fun fetchDailyReport(): String {
            calls++
            return response()
        }
    }

    private val fetcher = FakeFetcher { sample }
    private val refresh = RefreshFuturesQuotesUseCase(env.positions, env.specs, fetcher, env.futuresQuotes, env.clock, env.manualPrices)

    /** 預設四個契約都設定期交所代碼（和資料庫寫入的預設值相同） */
    private fun useDefaultQuoteCodes() {
        env.specs.specs.value = FuturesContractSpec.DEFAULTS.map { it.copy(quoteCode = it.code) }
    }

    private fun oldQuote(month: String, priceTimes100: Long) = FuturesQuote(
        contractCode = "SRF",
        contractMonth = month,
        priceTimes100 = priceTimes100,
        isSettlement = true,
        tradingDate = LocalDate(2026, 11, 13),
        fetchedAt = Instant.parse("2026-11-14T01:00:00Z")
    )

    // 雜項 23（2026-12-07 同意修改）：原本只存有部位的契約月份（共 2 筆），改成順便存各契約的近月價格
    @Test
    fun `抓有未平倉部位的契約月份 寫入結算價 並順便存各契約近月`() = runTest {
        useDefaultQuoteCodes()
        env.addOpenPosition(lots = 3L, contractCode = "SRF", contractMonth = "202612")
        env.addOpenPosition(lots = 1L, contractCode = "TX", contractMonth = "202701", openPriceTimes100 = 3_500_000L)

        val result = refresh()

        assertEquals(listOf("SRF 202612", "TX 202701"), result.updated)
        assertTrue(result.failed.isEmpty())
        val saved = env.futuresQuotes.quotes.value.associateBy { it.contractCode to it.contractMonth }
        assertEquals(8_440L, saved.getValue("SRF" to "202612").priceTimes100)
        assertEquals(3_593_300L, saved.getValue("TX" to "202701").priceTimes100)
        assertEquals(LocalDate(2026, 11, 20), saved.getValue("SRF" to "202612").tradingDate)
        // 近月 202612：SRF 已經在上面（有部位），不重複；週契約（202612W1）不算
        assertEquals(listOf("MTX 202612", "TMF 202612", "TX 202612"), result.nearMonth)
        assertEquals(3_580_000L, saved.getValue("MTX" to "202612").priceTimes100)
        assertEquals(5, env.futuresQuotes.quotes.value.size)
    }

    @Test
    fun `已平倉的部位不抓`() = runTest {
        useDefaultQuoteCodes()
        val id = env.addOpenPosition(lots = 1L, contractCode = "SRF", contractMonth = "202612")
        CloseFuturesPositionUseCase(env.positions)(id, 1L, LocalDate(2026, 11, 18), 8_500L, 0L)

        val result = refresh()

        assertTrue(result.updated.isEmpty() && result.failed.isEmpty())
        assertEquals(0, fetcher.calls)
    }

    @Test
    fun `契約沒有期交所代碼 或資料裡找不到該月份 列為抓不到 舊價格不動`() = runTest {
        env.specs.specs.value = FuturesContractSpec.DEFAULTS // quoteCode 都是 null
        env.futuresQuotes.saveAll(listOf(oldQuote("202612", 8_000L)))
        env.addOpenPosition(lots = 1L, contractCode = "SRF", contractMonth = "202612")

        val noCode = refresh()
        assertEquals(listOf("SRF 202612"), noCode.failed)

        useDefaultQuoteCodes()
        env.addOpenPosition(lots = 1L, contractCode = "SRF", contractMonth = "203001")
        val notFound = refresh()

        assertEquals(listOf("SRF 203001"), notFound.failed)
        // 202612 這次有抓到就更新，203001 沒資料就不寫
        assertEquals(listOf("SRF 202612"), notFound.updated)
        assertTrue(env.futuresQuotes.quotes.value.none { it.contractMonth == "203001" })
    }

    @Test
    fun `整個抓取失敗時全部列為抓不到並附原因 舊價格不動`() = runTest {
        useDefaultQuoteCodes()
        env.futuresQuotes.saveAll(listOf(oldQuote("202612", 8_000L)))
        env.addOpenPosition(lots = 1L, contractCode = "SRF", contractMonth = "202612")
        fetcher.response = { throw IOException("HTTP 503") }

        val result = refresh()

        assertEquals(listOf("SRF 202612"), result.failed)
        assertNotNull(result.error)
        assertEquals(8_000L, env.futuresQuotes.quotes.value.single().priceTimes100)
    }

    @Test
    fun `取用順序 沒有手動現價時用自動抓的價格 不用 0050 概估`() = runTest {
        useDefaultQuoteCodes()
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L, contractCode = "SRF", contractMonth = "202612")
        env.spot.quotePrices.value = mapOf("0050" to java.math.BigDecimal("90.00"))
        refresh()

        val overview = env.observeOverview().first()
        val price = overview.openValuations.single().price!!

        assertEquals(FuturesPriceSource.AUTO, price.source)
        assertEquals(8_440L, price.priceTimes100)
        assertEquals(LocalDate(2026, 11, 20), price.quoteDate)
        // 3 口 × 84.40 × 1,000
        assertEquals(253_200L, overview.notional.net)
        assertEquals(java.math.BigDecimal("23.7"), HedgeDisplayRounding.ratioToPercent(overview.ratio.ratio!!))
    }

    @Test
    fun `取用順序 手動現價優先於自動抓的價格 清除手動現價後改回自動`() = runTest {
        useDefaultQuoteCodes()
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L, contractCode = "SRF", contractMonth = "202612")
        refresh()
        env.setManualPrice(8_600L, contractCode = "SRF", contractMonth = "202612")

        assertEquals(FuturesPriceSource.MANUAL, env.observeOverview().first().openValuations.single().price!!.source)

        env.manualPrices.delete("SRF", "202612")

        assertEquals(FuturesPriceSource.AUTO, env.observeOverview().first().openValuations.single().price!!.source)
    }

    @Test
    fun `手動現價在結算價產生前輸入 抓到新價格後清除 改用期交所價格`() = runTest {
        useDefaultQuoteCodes()
        env.addOpenPosition(lots = 3L, contractCode = "SRF", contractMonth = "202612")
        // 11/16 輸入，比 11/20 13:45 的結算價舊
        env.setManualPrice(8_600L, contractCode = "SRF", contractMonth = "202612")

        val result = refresh()

        assertEquals(listOf("SRF 202612"), result.clearedManual)
        assertTrue(env.manualPrices.observeAll().first().isEmpty())
        val price = env.observeOverview().first().openValuations.single().price!!
        assertEquals(FuturesPriceSource.AUTO, price.source)
        assertEquals(8_440L, price.priceTimes100)
    }

    @Test
    fun `手動現價在結算價產生後輸入 例如週六輸入夜盤價 抓到同一天的結算價時保留手動現價`() = runTest {
        useDefaultQuoteCodes()
        env.addOpenPosition(lots = 3L, contractCode = "SRF", contractMonth = "202612")
        env.clock.now = Instant.parse("2026-11-21T13:52:00Z") // 台灣時間 11/21 21:52
        env.setManualPrice(7_920L, contractCode = "SRF", contractMonth = "202612")

        val result = refresh()

        assertTrue(result.clearedManual.isEmpty())
        val price = env.observeOverview().first().openValuations.single().price!!
        assertEquals(FuturesPriceSource.MANUAL, price.source)
        assertEquals(7_920L, price.priceTimes100)
    }

    @Test
    fun `手動現價失效的時間點是交易日台灣時間 13點45分`() {
        val date = LocalDate(2026, 11, 20)

        assertTrue(ManualPriceExpiry.isSuperseded(Instant.parse("2026-11-20T05:44:59Z"), date))
        assertFalse(ManualPriceExpiry.isSuperseded(Instant.parse("2026-11-20T05:45:00Z"), date))
    }

    @Test
    fun `契約設定的期交所代碼去掉空白並轉大寫 空白代表不抓`() = runTest {
        val update = UpdateFuturesContractSpecUseCase(env.specs)
        val srf = FuturesContractSpec.DEFAULTS.first { it.code == "SRF" }

        update(srf.copy(quoteCode = " srf "))
        assertEquals("SRF", env.specs.specs.value.first { it.code == "SRF" }.quoteCode)

        update(srf.copy(quoteCode = "  "))
        assertEquals(null, env.specs.specs.value.first { it.code == "SRF" }.quoteCode)
    }

    @Test
    fun `1 小時內已經抓過就不再送請求 超過 1 小時才重抓`() = runTest {
        useDefaultQuoteCodes()
        env.addOpenPosition(lots = 1L, contractCode = "SRF", contractMonth = "202612")
        env.clock.now = Instant.parse("2026-11-21T01:00:00Z")
        refresh()
        assertEquals(1, fetcher.calls)

        env.clock.now = Instant.parse("2026-11-21T01:59:00Z")
        val skipped = refresh()
        assertTrue(skipped.skippedAsFresh)
        assertEquals(1, fetcher.calls)

        env.clock.now = Instant.parse("2026-11-21T02:00:00Z")
        val again = refresh()
        assertEquals(false, again.skippedAsFresh)
        assertEquals(2, fetcher.calls)
    }

    @Test
    fun `有新的契約月份還沒抓過時 即使其他的 1 小時內抓過也照樣送請求`() = runTest {
        useDefaultQuoteCodes()
        env.addOpenPosition(lots = 1L, contractCode = "SRF", contractMonth = "202612")
        env.clock.now = Instant.parse("2026-11-21T01:00:00Z")
        refresh()

        env.addOpenPosition(lots = 1L, contractCode = "SRF", contractMonth = "202701")
        env.clock.now = Instant.parse("2026-11-21T01:10:00Z")
        val result = refresh()

        assertEquals(2, fetcher.calls)
        assertEquals(listOf("SRF 202612", "SRF 202701"), result.updated)
    }

    // ---------- 雜項 21：已過結算日的月份 ----------

    @Test
    fun `已過結算日的月份不送請求 也不列為抓不到`() = runTest {
        useDefaultQuoteCodes()
        env.clock.today = LocalDate(2026, 11, 19) // 202611 的預估結算日是 11/18
        env.addOpenPosition(lots = 1L, contractCode = "SRF", contractMonth = "202611")
        env.addOpenPosition(lots = 3L, contractCode = "SRF", contractMonth = "202612")

        val result = refresh()

        assertEquals(listOf("SRF 202612"), result.updated)
        assertTrue(result.failed.isEmpty())
        assertEquals(listOf("SRF 202611"), result.expired)
        assertTrue(env.futuresQuotes.quotes.value.none { it.contractMonth == "202611" })
    }

    @Test
    fun `全部都過結算日時不送請求`() = runTest {
        useDefaultQuoteCodes()
        env.clock.today = LocalDate(2026, 11, 19)
        env.addOpenPosition(lots = 1L, contractCode = "SRF", contractMonth = "202611")

        val result = refresh()

        assertEquals(0, fetcher.calls)
        assertTrue(result.updated.isEmpty() && result.failed.isEmpty())
        assertEquals(listOf("SRF 202611"), result.expired)
    }

    @Test
    fun `結算日當天照常抓`() = runTest {
        useDefaultQuoteCodes()
        env.clock.today = LocalDate(2026, 11, 18)
        env.addOpenPosition(lots = 1L, contractCode = "SRF", contractMonth = "202611")

        val result = refresh()

        assertEquals(1, fetcher.calls)
        assertTrue(result.expired.isEmpty())
    }

    // ---------- 雜項 24 第二段：日行情不蓋掉較新的 MIS 價格 ----------

    @Test
    fun `已經有比日行情新的交易日價格時 日行情不覆蓋`() = runTest {
        useDefaultQuoteCodes()
        env.addOpenPosition(lots = 3L, contractCode = "SRF", contractMonth = "202612")
        // MIS 已寫入 11/21 的盤中價；日行情樣本是 11/20
        env.futuresQuotes.saveAll(
            listOf(FuturesQuote("SRF", "202612", 8_500L, false, LocalDate(2026, 11, 21), Instant.parse("2026-11-21T01:00:00Z")))
        )
        env.clock.now = Instant.parse("2026-11-21T03:00:00Z")

        refresh()

        val srf = env.futuresQuotes.quotes.value.single { it.contractCode == "SRF" && it.contractMonth == "202612" }
        assertEquals(8_500L, srf.priceTimes100)
        assertEquals(LocalDate(2026, 11, 21), srf.tradingDate)
    }
}
