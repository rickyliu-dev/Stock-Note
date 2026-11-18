package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.FakeFuturesContractSpecRepository
import com.example.stock.core.domain.hedge.fake.FakeSpotHoldingsSource
import com.example.stock.core.domain.hedge.fake.FakeSpotQuoteRefresher
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.SpotHolding
import java.math.BigDecimal
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 雜項 9：避險頁更新報價 */
class RefreshHedgeQuotesUseCaseTest {

    private val spot = FakeSpotHoldingsSource()
    private val specs = FakeFuturesContractSpecRepository()
    private val refresher = FakeSpotQuoteRefresher()
    private val refreshQuotes = RefreshHedgeQuotesUseCase(spot, specs, refresher)

    private fun holding(accountId: Long, symbol: String) =
        SpotHolding(accountId = accountId, symbol = symbol, shares = BigDecimal.ONE, price = BigDecimal.TEN)

    @Test
    fun `會抓所有帳戶的持股代號與契約的 proxySymbol 而且不重複`() = runTest {
        spot.holdings.value = listOf(
            holding(1L, "00685L"),
            holding(1L, "006208"),
            holding(2L, "2330"),
            holding(2L, "006208")
        )

        val result = refreshQuotes()

        // 預設契約只有 SRF 有 proxySymbol（0050）；目前帳戶沒有 0050 也要抓
        assertEquals(listOf("0050", "006208", "00685L", "2330"), result.requestedSymbols)
        assertEquals(listOf(listOf("0050", "006208", "00685L", "2330")), refresher.requests)
    }

    @Test
    fun `抓不到的代號出現在結果裡`() = runTest {
        spot.holdings.value = listOf(holding(1L, "0050"), holding(2L, "2330"), holding(2L, "9999"))
        refresher.failing = setOf("9999")

        val result = refreshQuotes()

        assertEquals(listOf("9999"), result.failedSymbols)
        assertEquals(2, result.succeededCount)
    }

    @Test
    fun `沒有持股也沒有 proxySymbol 時不呼叫抓價`() = runTest {
        specs.specs.value = listOf(FuturesContractSpec(code = "TX", displayName = "大台", multiplier = 200L))

        val result = refreshQuotes()

        assertTrue(result.requestedSymbols.isEmpty())
        assertTrue(refresher.requests.isEmpty())
    }

    @Test
    fun `只有 proxySymbol 時仍會抓 0050`() = runTest {
        val result = refreshQuotes()

        assertEquals(listOf("0050"), result.requestedSymbols)
    }
}
