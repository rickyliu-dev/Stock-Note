package com.example.stock.core.data.hedge

import com.example.stock.core.domain.quote.StockQuote
import com.example.stock.core.domain.model.StockDetail
import com.example.stock.core.domain.repository.StockRepository
import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.domain.hedge.fake.FakeHedgeClock
import com.example.stock.core.domain.quote.RefreshQuotesUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 雜項 9：用核心既有的抓價方法更新報價快取 */
class CoreSpotQuoteRefresherTest {

    private val stockRepository = mockk<StockRepository>()
    private val transactionRepository = mockk<TransactionRepository>(relaxed = true)
    private val clock = FakeHedgeClock()

    // 卡 A4：這裡測的是逐檔的備援流程，所以批次一律失敗；批次的測試在 CoreSpotQuoteRefresherBatchTest
    private val batchFails = mockk<RefreshQuotesUseCase> {
        coEvery { this@mockk.invoke(any(), any()) } throws RuntimeException("批次失敗")
    }
    private val refresher = CoreSpotQuoteRefresher(stockRepository, transactionRepository, clock, batchFails)

    @Test
    fun `抓到的報價寫回快取 抓不到的代號不寫入 不會被覆蓋成 0`() = runTest {
        coEvery { stockRepository.fetchStockDetail("0050") } returns StockDetail(103.0, 1.0, 0.98)
        coEvery { stockRepository.fetchStockDetail("2330") } returns null
        coEvery { stockRepository.fetchStockDetail("9999") } returns StockDetail(0.0, 0.0, 0.0)

        val failed = refresher.refresh(listOf("0050", "2330", "9999"))

        assertEquals(setOf("2330", "9999"), failed)
        coVerify(exactly = 1) {
            transactionRepository.savePriceCache(mapOf("0050" to StockQuote(103.0, 1.0, 0.98)))
        }
    }

    @Test
    fun `抓價丟出例外時當成抓不到 其他代號照常更新`() = runTest {
        coEvery { stockRepository.fetchStockDetail("0050") } throws RuntimeException("網路錯誤")
        coEvery { stockRepository.fetchStockDetail("2330") } returns StockDetail(1000.0, 5.0, 0.5)

        val failed = refresher.refresh(listOf("0050", "2330"))

        assertEquals(setOf("0050"), failed)
        coVerify(exactly = 1) {
            transactionRepository.savePriceCache(mapOf("2330" to StockQuote(1000.0, 5.0, 0.5)))
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `更新途中被取消時已抓到的報價仍寫回快取`() = runTest {
        coEvery { stockRepository.fetchStockDetail("0050") } returns StockDetail(103.0, 1.0, 0.98)
        coEvery { stockRepository.fetchStockDetail("2330") } returns StockDetail(1000.0, 5.0, 0.5)

        // 模擬離開週檢視頁：抓完第一檔、在間隔等待時被取消
        val job = launch { refresher.refresh(listOf("0050", "2330")) }
        advanceTimeBy(100)
        job.cancel()
        advanceUntilIdle()

        coVerify(exactly = 1) {
            transactionRepository.savePriceCache(mapOf("0050" to StockQuote(103.0, 1.0, 0.98)))
        }
        coVerify(exactly = 0) { stockRepository.fetchStockDetail("2330") }
    }

    @Test
    fun `全部抓不到時不寫快取`() = runTest {
        coEvery { stockRepository.fetchStockDetail(any()) } returns null

        refresher.refresh(listOf("0050"))

        coVerify(exactly = 0) { transactionRepository.savePriceCache(any()) }
    }

    @Test
    fun `更新後記下時間 還沒更新前是 null`() = runTest {
        coEvery { stockRepository.fetchStockDetail(any()) } returns StockDetail(103.0, 0.0, 0.0)
        assertNull(refresher.lastRefreshedAt.first())

        refresher.refresh(listOf("0050"))

        assertEquals(clock.now, refresher.lastRefreshedAt.first())
    }
}
