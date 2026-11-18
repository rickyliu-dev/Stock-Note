package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.HedgeSymbolConfig
import com.example.stock.core.domain.hedge.fake.FakeHedgeSymbolConfigRepository
import com.example.stock.core.domain.hedge.fake.FakeSpotHoldingsSource
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.SpotAccount
import com.example.stock.core.domain.hedge.model.SpotHolding
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ObserveHedgeSymbolsUseCaseTest {

    private val spot = FakeSpotHoldingsSource()
    private val configs = FakeHedgeSymbolConfigRepository()
    private val observeSymbols = ObserveHedgeSymbolsUseCase(spot, configs)
    private val updateConfig = UpdateHedgeSymbolConfigUseCase(configs, spot)

    private fun holding(accountId: Long, symbol: String, shares: Long, price: Long) = SpotHolding(
        accountId = accountId,
        symbol = symbol,
        name = "測試$symbol",
        shares = BigDecimal(shares),
        price = BigDecimal(price)
    )

    @Before
    fun setUp() {
        spot.accounts.value = listOf(SpotAccount(1L, "長期"), SpotAccount(2L, "波段"))
        spot.holdings.value = listOf(
            holding(1L, "0050", shares = 1_000L, price = 100L),
            holding(1L, "00685L", shares = 1_000L, price = 50L),
            holding(2L, "0050", shares = 500L, price = 100L),
            holding(2L, "2330", shares = 100L, price = 1_000L)
        )
    }

    @Test
    fun `持股依帳戶分組 順序與帳戶清單相同`() = runTest {
        val result = observeSymbols().first()

        assertEquals(listOf("長期", "波段"), result.groups.map { it.accountName })
        assertEquals(listOf("0050", "00685L"), result.groups[0].rows.map { it.symbol })
        assertEquals(listOf("0050", "2330"), result.groups[1].rows.map { it.symbol })
    }

    @Test
    fun `沒設定過的標的顯示為不勾選 權重 1 且不寫入資料庫`() = runTest {
        val row = observeSymbols().first().groups[1].rows.first { it.symbol == "2330" }

        assertFalse(row.includeInExposure)
        assertEquals(100L, row.weightTimes100)
        assertFalse(row.isConfigured)
        assertTrue(row.hasHolding)
        assertTrue(configs.configs.value.isEmpty())
    }

    @Test
    fun `有設定但已無持股的列仍列出並標示沒有持股`() = runTest {
        configs.configs.value = listOf(
            HedgeSymbolConfig(accountId = 1L, symbol = "006208", includeInExposure = true, weightTimes100 = 100L)
        )

        val result = observeSymbols().first()
        val row = result.groups[0].rows.last()

        assertEquals("006208", row.symbol)
        assertFalse(row.hasHolding)
        assertTrue(row.isConfigured)
        assertEquals(0L, row.weightedValue)
        // 沒有持股就不會算進避險基礎
        assertEquals(0L, result.baseValue)
    }

    @Test
    fun `同一代號在兩個帳戶的設定各自獨立`() = runTest {
        updateConfig(accountId = 1L, symbol = "0050", includeInExposure = true, weightTimes100 = 100L)

        val result = observeSymbols().first()

        assertTrue(result.groups[0].rows.first { it.symbol == "0050" }.includeInExposure)
        assertFalse(result.groups[1].rows.first { it.symbol == "0050" }.includeInExposure)
        // 只算帳戶 1 的 0050：1,000 股 × 100 元
        assertEquals(100_000L, result.baseValue)
    }

    @Test
    fun `勾選後避險基礎合計與每列的加權市值跟著權重變動`() = runTest {
        updateConfig(1L, "0050", includeInExposure = true, weightTimes100 = 100L)
        updateConfig(1L, "00685L", includeInExposure = true, weightTimes100 = 200L)
        updateConfig(2L, "2330", includeInExposure = true, weightTimes100 = 90L)

        val result = observeSymbols().first()

        // 100,000 ＋ 50,000 × 2 ＋ 100,000 × 0.9
        assertEquals(290_000L, result.baseValue)
        assertEquals(100_000L, result.groups[0].rows.first { it.symbol == "00685L" }.weightedValue)
        assertEquals(90_000L, result.groups[1].rows.first { it.symbol == "2330" }.weightedValue)
    }

    @Test
    fun `帳戶已不存在的設定不列出也不影響合計`() = runTest {
        configs.configs.value = listOf(
            HedgeSymbolConfig(accountId = 99L, symbol = "0050", includeInExposure = true, weightTimes100 = 100L)
        )

        val result = observeSymbols().first()

        assertEquals(listOf(1L, 2L), result.groups.map { it.accountId })
        assertEquals(0L, result.baseValue)
    }

    @Test
    fun `沒有任何持股與設定的帳戶不顯示`() = runTest {
        spot.accounts.value = spot.accounts.value + SpotAccount(3L, "空帳戶")

        assertEquals(listOf(1L, 2L), observeSymbols().first().groups.map { it.accountId })
    }

    @Test
    fun `權重超出範圍時不儲存並說明原因`() = runTest {
        val error = runCatching {
            updateConfig(1L, "0050", includeInExposure = true, weightTimes100 = 1_000L)
        }.exceptionOrNull()

        assertTrue(error is HedgeInputException)
        assertTrue(configs.configs.value.isEmpty())
    }

    @Test
    fun `非新台幣帳戶的持股照樣列出但不能勾選也不計入`() = runTest {
        spot.accounts.value = spot.accounts.value + SpotAccount(3L, "美股", currency = "USD")
        spot.holdings.value = spot.holdings.value +
            holding(3L, "AAPL", shares = 10L, price = 200L).copy(currency = "USD")
        configs.configs.value = listOf(
            HedgeSymbolConfig(accountId = 3L, symbol = "AAPL", includeInExposure = true, weightTimes100 = 100L)
        )

        val result = observeSymbols().first()
        val row = result.groups.first { it.accountId == 3L }.rows.single()

        assertFalse(row.isHedgeCurrency)
        assertEquals("USD", row.currency)
        // 舊的勾選也顯示成沒勾，避險基礎不含 AAPL
        assertFalse(row.includeInExposure)
        assertEquals(0L, result.baseValue)
    }

    @Test
    fun `非新台幣帳戶的標的不能勾選計入 但可以取消勾選`() = runTest {
        spot.accounts.value = spot.accounts.value + SpotAccount(3L, "美股", currency = "USD")

        val error = runCatching {
            updateConfig(accountId = 3L, symbol = "AAPL", includeInExposure = true, weightTimes100 = 100L)
        }.exceptionOrNull()
        updateConfig(accountId = 3L, symbol = "AAPL", includeInExposure = false, weightTimes100 = 100L)

        assertTrue(error is HedgeInputException)
        assertFalse(configs.configs.value.single().includeInExposure)
    }
}
