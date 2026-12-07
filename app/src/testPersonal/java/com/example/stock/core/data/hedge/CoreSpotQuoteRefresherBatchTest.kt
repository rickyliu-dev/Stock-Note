package com.example.stock.core.data.hedge

import com.example.stock.core.domain.quote.StockQuote
import com.example.stock.core.domain.model.StockDetail
import com.example.stock.core.domain.repository.StockRepository
import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.domain.hedge.fake.FakeHedgeClock
import com.example.stock.core.domain.quote.PriceQuote
import com.example.stock.core.domain.quote.RefreshQuotesResult
import com.example.stock.core.domain.quote.RefreshQuotesUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/** 卡 A4：避險頁先用批次抓台股，沒抓到的才逐檔 */
@OptIn(ExperimentalCoroutinesApi::class)
class CoreSpotQuoteRefresherBatchTest {

    private val stockRepository = mockk<StockRepository>()
    private val transactionRepository = mockk<TransactionRepository>(relaxed = true)
    private val clock = FakeHedgeClock()
    private val batch = mockk<RefreshQuotesUseCase>()
    private val refresher = CoreSpotQuoteRefresher(stockRepository, transactionRepository, clock, batch)

    private fun batchReturns(vararg symbols: String) {
        coEvery { batch.invoke(any(), any()) } returns
            RefreshQuotesResult(symbols.associateWith { PriceQuote(1.0, 0.0, 0.0) }, emptySet(), null)
    }

    @Test
    fun `批次全部抓到 不逐檔 不等待 由批次寫回快取`() = runTest {
        batchReturns("0050", "2330")

        val failed = refresher.refresh(listOf("0050", "2330"))

        assertEquals(emptySet<String>(), failed)
        assertEquals(0L, currentTime)
        assertEquals(clock.now, refresher.lastRefreshedAt.first())
        coVerify(exactly = 1) { batch.invoke(listOf("0050", "2330"), false) }
        coVerify(exactly = 0) { stockRepository.fetchStockDetail(any()) }
        coVerify(exactly = 0) { transactionRepository.savePriceCache(any()) }
    }

    @Test
    fun `批次沒抓到的才逐檔 只寫回逐檔抓到的`() = runTest {
        batchReturns("0050")
        coEvery { stockRepository.fetchStockDetail("AAPL") } returns StockDetail(300.0, 1.0, 0.3)
        coEvery { stockRepository.fetchStockDetail("9999") } returns null

        val failed = refresher.refresh(listOf("0050", "AAPL", "9999"))

        assertEquals(setOf("9999"), failed)
        coVerify(exactly = 0) { stockRepository.fetchStockDetail("0050") }
        coVerify(exactly = 1) {
            transactionRepository.savePriceCache(mapOf("AAPL" to StockQuote(300.0, 1.0, 0.3)))
        }
    }
}
