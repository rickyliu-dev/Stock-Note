package com.example.stock.core.data.repository

import com.example.stock.core.domain.quote.StockQuote
import com.example.stock.core.data.model.AccountEntity
import com.example.stock.core.data.model.StockPriceEntity
import com.example.stock.core.data.model.Transaction
import com.example.stock.core.data.model.TransactionDao
import com.example.stock.core.domain.asset.AssetHistoryStaleRepository
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionRepositoryImplTest {

    private val dao = mockk<TransactionDao>(relaxed = true)
    private val staleRepository = mockk<AssetHistoryStaleRepository>(relaxed = true)

    @Before
    fun setUp() {
        every { dao.getAllAccounts() } returns flowOf(emptyList())
        every { dao.getAllTransactions() } returns flowOf(emptyList())
        every { dao.getAllCachedPricesFlow() } returns flowOf(emptyList())
    }

    private fun TestScope.createRepo() = TransactionRepositoryImpl(
        transactionDao = dao,
        appScope = CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
        staleRepository = staleRepository
    )

    // ---------- 預設帳戶 ----------

    @Test
    fun `沒有任何帳戶時建立預設帳戶`() = runTest {
        createRepo()
        coVerify(exactly = 1) {
            dao.upsertAccount(match { it.id == 1L && it.name == "預設帳戶" && it.currency == "TWD" })
        }
    }

    @Test
    fun `已有帳戶時不建立預設帳戶`() = runTest {
        every { dao.getAllAccounts() } returns
                flowOf(listOf(AccountEntity(id = 7L, name = "我的帳戶", currency = "TWD")))
        createRepo()
        coVerify(exactly = 0) { dao.upsertAccount(any()) }
    }

    // ---------- 報價快取轉換 ----------

    @Test
    fun `stockPricesFlow 把 Entity 轉成以代號為 key 的報價`() = runTest {
        every { dao.getAllCachedPricesFlow() } returns flowOf(
            listOf(
                StockPriceEntity(symbol = "2330", price = 1000.0, change = 10.0, changePercent = 1.0),
                StockPriceEntity(symbol = "AAPL", price = 200.0, change = -2.0, changePercent = -1.0)
            )
        )
        val prices = createRepo().stockPricesFlow.first()

        assertEquals(setOf("2330", "AAPL"), prices.keys)
        assertEquals(1000.0, prices.getValue("2330").currentPrice, 0.0001)
        assertEquals(-2.0, prices.getValue("AAPL").change, 0.0001)
        assertEquals(-1.0, prices.getValue("AAPL").changePercent, 0.0001)
    }

    @Test
    fun `getPriceCache 把 Entity 轉成 Map`() = runTest {
        coEvery { dao.getAllCachedPrices() } returns listOf(
            StockPriceEntity(symbol = "2330", price = 1000.0, change = 10.0, changePercent = 1.0)
        )
        val cache = createRepo().getPriceCache()

        assertEquals(1, cache.size)
        assertEquals(1000.0, cache.getValue("2330").currentPrice, 0.0001)
    }

    @Test
    fun `savePriceCache 把報價 Map 轉回 Entity 存入`() = runTest {
        val repo = createRepo()
        repo.savePriceCache(
            mapOf("2330" to StockQuote(currentPrice = 1000.0, change = 10.0, changePercent = 1.0))
        )

        val saved = slot<List<StockPriceEntity>>()
        coVerify { dao.insertStockPrices(capture(saved)) }
        assertEquals(1, saved.captured.size)
        assertEquals("2330", saved.captured[0].symbol)
        assertEquals(1000.0, saved.captured[0].price, 0.0001)
        assertEquals(10.0, saved.captured[0].change, 0.0001)
    }

    // ---------- 匯入 ----------

    @Test
    fun `匯入會用指定名稱與 TWD 建立新帳戶並回傳其 id`() = runTest {
        coEvery { dao.insertAccount(any()) } returns 5L

        val id = createRepo().importTransactionsToNewAccount("匯入帳戶", emptyList())

        assertEquals(5L, id)
        coVerify { dao.insertAccount(match { it.name == "匯入帳戶" && it.currency == "TWD" }) }
    }

    // ---------- 匯入到新帳戶 ----------

    private fun sampleItem(accountId: Long, symbol: String) = TransactionItem(
        id = 0L,
        accountId = accountId,
        type = TransactionType.BUY,
        symbol = symbol,
        name = "測試",
        price = 100.0,
        shares = 1000,
        date = LocalDate(2026, 1, 2),
        fee = 0.0,
        tax = 0.0,
        note = "",
        dividend = 0.0,
        total = 100000.0,
        participatingShares = 0
    )

    @Test
    fun `匯入時用傳入名稱建立新帳戶，每筆交易都改指派到新帳戶 id`() = runTest {
        val newId = 42L
        val accountSlot = slot<AccountEntity>()
        coEvery { dao.insertAccount(capture(accountSlot)) } returns newId

        val items = listOf(
            sampleItem(accountId = 1L, symbol = "2330"),
            sampleItem(accountId = 5L, symbol = "AAPL")
        )

        val result = createRepo().importTransactionsToNewAccount("匯入帳戶", items)

        assertEquals(newId, result)
        assertEquals("匯入帳戶", accountSlot.captured.name)
        assertEquals("TWD", accountSlot.captured.currency)

        val savedSlot = slot<List<Transaction>>()
        coVerify(exactly = 1) { dao.upsertTransactions(capture(savedSlot)) }
        assertEquals(2, savedSlot.captured.size)
        assertTrue(savedSlot.captured.all { it.accountId == newId })
        assertEquals(listOf("2330", "AAPL"), savedSlot.captured.map { it.symbol })
    }

    // ---------- 股票換帳戶 ----------

    @Test
    fun `換帳戶時一次寫入 兩個帳戶的走勢都標成過期`() = runTest {
        val day = LocalDate(2026, 3, 4)
        val moved = TransactionItem(
            id = 5L, accountId = 2L, type = TransactionType.BUY, symbol = "1111", name = "測試", price = 10.0, shares = 100,
            date = day, fee = 0.0, note = "", dividend = 0.0, total = 1_000.0, participatingShares = 0
        )
        val cash = moved.copy(id = 0L, accountId = 1L, type = TransactionType.WITHDRAW, symbol = "CASH", shares = 0)
        coEvery { dao.getTransactionById(5L) } returns Transaction(id = 5L, accountId = 1L, symbol = "1111", date = "2026-03-04")
        coEvery { dao.applyStockMove(any(), any(), any()) } returns listOf(9L)

        assertEquals(listOf(9L), createRepo().applyStockMove(listOf(moved), listOf(cash), emptyList()))

        coVerify(exactly = 1) {
            dao.applyStockMove(match { it.single().accountId == 2L }, match { it.single().type == TransactionType.WITHDRAW }, emptyList())
        }
        coVerify { staleRepository.markStale(1L, day) }
        coVerify { staleRepository.markStale(2L, day) }
    }

    // ---------- 依帳戶 / 股票代號查詢 ----------

    @Test
    fun `依股票代號查詢時只向資料庫查該帳戶該股票，並轉成 UI Model`() = runTest {
        every { dao.getTransactionsBySymbol(2L, "2330") } returns flowOf(
            listOf(Transaction(id = 5L, accountId = 2L, symbol = "2330", shares = 1000, date = "2026-10-29"))
        )

        val items = createRepo().transactionsBySymbol(2L, "2330").first()

        assertEquals(1, items.size)
        assertEquals(5L, items[0].id)
        assertEquals(LocalDate(2026, 10, 29), items[0].date)
    }

    @Test
    fun `依帳戶查詢時只向資料庫查該帳戶`() = runTest {
        every { dao.getTransactionsByAccount(3L) } returns flowOf(
            listOf(Transaction(id = 7L, accountId = 3L, date = "2026-10-01"))
        )

        val items = createRepo().transactionsByAccount(3L).first()

        assertEquals(listOf(7L), items.map { it.id })
    }

    // ---------- 新增並回傳 id ----------

    @Test
    fun `新增交易回傳資料庫產生的 id`() = runTest {
        val savedSlot = slot<Transaction>()
        coEvery { dao.insertTransaction(capture(savedSlot)) } returns 99L

        val id = createRepo().insert(sampleItem(accountId = 2L, symbol = "2330"))

        assertEquals(99L, id)
        assertEquals(2L, savedSlot.captured.accountId)
        assertEquals("2026-01-02", savedSlot.captured.date)
    }

    @Test
    fun `新增交易的 id 不是 0 時拒絕`() = runTest {
        val repo = createRepo()

        assertThrows(IllegalArgumentException::class.java) {
            kotlinx.coroutines.runBlocking { repo.insert(sampleItem(accountId = 2L, symbol = "2330").copy(id = 5L)) }
        }
        coVerify(exactly = 0) { dao.insertTransaction(any()) }
    }
}
