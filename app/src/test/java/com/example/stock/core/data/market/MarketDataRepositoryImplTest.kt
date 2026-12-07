package com.example.stock.core.data.market

import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.domain.market.DailyClose
import com.example.stock.core.domain.market.DailyCloseTable
import com.example.stock.core.domain.market.MarketDataFormatException
import com.example.stock.core.domain.market.MarketDataRemoteDataSource
import com.example.stock.core.domain.market.MarketMeta
import com.example.stock.core.domain.market.UnsupportedSchemaException
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import java.math.BigDecimal
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 卡 A2：DAO 用 mock 存進記憶體的表，不測 SQL */
class MarketDataRepositoryImplTest {

    private val date = LocalDate(2026, 11, 27)
    private val rows = linkedMapOf<Pair<String, String>, DailyCloseEntity>()

    private val remote = mockk<MarketDataRemoteDataSource>()
    private val dao = mockk<DailyCloseDao>()
    private val transactions = mockk<TransactionRepository>()
    private val repository = MarketDataRepositoryImpl(remote, dao, transactions)

    init {
        coEvery { dao.findAllOn(any()) } answers { rows.values.filter { it.date == firstArg<String>() } }
        coEvery { dao.upsertAll(any()) } answers {
            firstArg<List<DailyCloseEntity>>().forEach { rows[it.date to it.symbol] = it }
        }
        coEvery { remote.meta() } returns MarketMeta(1, date, mapOf("close" to date))
        every { transactions.transactionsDesc } returns flowOf(emptyList())
    }

    private fun quote(close: String?) = DailyClose(
        open = null, high = null, low = null,
        close = close?.let(::BigDecimal), change = null, volume = 10L, stale = false
    )

    private fun table(date: LocalDate, vararg quotes: Pair<String, String?>) =
        DailyCloseTable(date, quotes.associate { (symbol, close) -> symbol to quote(close) })

    private fun holding(symbol: String) = mockk<TransactionItem> { every { this@mockk.symbol } returns symbol }

    private suspend fun errorOf(block: suspend () -> Unit): Throwable? = try {
        block()
        null
    } catch (e: Exception) {
        e
    }

    @Test
    fun `快取未命中會抓並寫入 第二次命中不打網路`() = runTest {
        coEvery { remote.close(date) } returns table(date, "0050" to "92.4")

        val first = repository.close(date, "0050")
        val second = repository.close(date, "0050")

        assertEquals(BigDecimal("92.40"), first?.close)
        assertEquals(first, second)
        assertEquals(9240L, rows.getValue("2026-11-27" to "0050").closeTimes100)
        coVerify(exactly = 1) { remote.close(any()) }
        coVerify(exactly = 1) { remote.meta() }
    }

    @Test
    fun `只寫入交易過的代號與這次要求的代號 空白代號不寫`() = runTest {
        coEvery { remote.close(date) } returns table(date, "0050" to "92.4", "2330" to "2180", "6488" to "511")
        every { transactions.transactionsDesc } returns flowOf(listOf(holding("2330"), holding("")))

        val result = repository.closes(date, listOf("0050"))

        assertEquals(setOf("0050"), result?.keys)
        assertEquals(setOf("0050", "2330"), rows.keys.map { it.second }.toSet())
    }

    @Test
    fun `收盤是 null 或代號不在檔案裡 回傳 null 而且不重抓`() = runTest {
        coEvery { remote.close(date) } returns table(date, "7777" to null)

        repeat(2) {
            assertNull(repository.close(date, "7777"))
            assertNull(repository.close(date, "AAPL"))
        }

        // 兩個代號各抓一次
        coVerify(exactly = 2) { remote.close(any()) }
    }

    @Test
    fun `404 回傳 null 不寫入 下次還會再查`() = runTest {
        coEvery { remote.close(date) } returns null

        assertNull(repository.closes(date, listOf("0050")))
        coVerify(exactly = 1) { remote.close(any()) }
        assertTrue(rows.isEmpty())

        coEvery { remote.close(date) } returns table(date, "0050" to "92.4")
        assertEquals(BigDecimal("92.40"), repository.close(date, "0050")?.close)
    }

    @Test
    fun `schema 不符時不抓收盤檔`() = runTest {
        coEvery { remote.meta() } throws UnsupportedSchemaException(2)

        assertTrue(errorOf { repository.close(date, "0050") } is UnsupportedSchemaException)
        coVerify(exactly = 0) { remote.close(any()) }
    }

    @Test
    fun `網路錯誤與日期不符都丟例外 不寫入`() = runTest {
        coEvery { remote.close(date) } throws IOException("斷線")
        assertTrue(errorOf { repository.close(date, "0050") } is IOException)

        coEvery { remote.close(date) } returns table(LocalDate(2026, 11, 26), "0050" to "92.4")
        assertTrue(errorOf { repository.close(date, "0050") } is MarketDataFormatException)

        assertTrue(rows.isEmpty())
    }

    @Test
    fun `同時要求同一天只下載一次`() = runTest {
        coEvery { remote.close(date) } coAnswers {
            delay(100)
            table(date, "0050" to "92.4")
        }

        List(3) { async { repository.close(date, "0050") } }.awaitAll()

        coVerify(exactly = 1) { remote.close(any()) }
    }

    @Test
    fun `停牌時往前找 不會拿快取裡更舊的收盤`() = runTest {
        val days = listOf(9, 10, 11, 12).map { LocalDate(2025, 6, it) }
        coEvery { remote.tradingDays(2025) } returns days
        coEvery { remote.tradingDays(2024) } returns emptyList()
        coEvery { remote.close(any()) } answers { table(firstArg()) }
        coEvery { remote.close(days[0]) } returns table(days[0], "0050" to "183.7")
        coEvery { remote.close(days[1]) } returns table(days[1], "0050" to "188.65")
        repository.close(days[0], "0050") // 快取裡只有 6/9

        assertEquals(BigDecimal("188.65"), repository.closeOnOrBefore(LocalDate(2025, 6, 12), "0050")?.close)
    }

    @Test
    fun `非交易日與跨年往前找到去年最後一個交易日`() = runTest {
        val lastDay = LocalDate(2025, 12, 31)
        coEvery { remote.tradingDays(2026) } returns listOf(LocalDate(2026, 1, 2))
        coEvery { remote.tradingDays(2025) } returns listOf(lastDay)
        coEvery { remote.close(lastDay) } returns table(lastDay, "0050" to "80")

        assertEquals(BigDecimal("80.00"), repository.closeOnOrBefore(LocalDate(2026, 1, 1), "0050")?.close)
        coVerify(exactly = 1) { remote.close(any()) }
    }

    @Test
    fun `往前最多找 10 個交易日`() = runTest {
        coEvery { remote.tradingDays(2026) } returns (1..20).map { LocalDate(2026, 11, it) }
        coEvery { remote.close(any()) } answers { table(firstArg()) }

        assertNull(repository.closeOnOrBefore(LocalDate(2026, 11, 20), "0050"))
        coVerify(exactly = 10) { remote.close(any()) }
    }

    @Test
    fun `某日缺哪些代號不打網路 查過沒有收盤的不算缺`() = runTest {
        coEvery { remote.close(date) } returns table(date, "0050" to "92.4")
        repository.closes(date, listOf("0050", "AAPL"))

        assertEquals(setOf("2330"), repository.missingSymbols(date, listOf("0050", "AAPL", "2330")))
        coVerify(exactly = 1) { remote.close(any()) }
    }

    @Test
    fun `最新收盤日用 meta 的 close 日期`() = runTest {
        val closeDate = LocalDate(2026, 11, 26)
        coEvery { remote.meta() } returns MarketMeta(1, date, mapOf("close" to closeDate))

        assertEquals(closeDate, repository.latestCloseDate())
    }
}
