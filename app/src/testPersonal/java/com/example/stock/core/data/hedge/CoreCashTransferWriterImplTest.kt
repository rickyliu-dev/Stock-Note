package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.model.Account
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.quote.StockQuote
import com.example.stock.core.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 卡 56：寫進核心的入金／出金和使用者手動新增的長得一樣 */
class CoreCashTransferWriterImplTest {

    private val repository = InMemoryTransactionRepository()
    private val writer = CoreCashTransferWriterImpl(repository)
    private val day = LocalDate(2026, 12, 10)

    @Test
    fun `期貨出金在核心是入金 欄位同手動新增`() = runTest {
        val id = writer.insert(1L, day, FuturesCashTransferDirection.WITHDRAW, 30_000L, "維持率 420% 出金")

        val item = repository.getTransactionItemById(id)!!
        assertEquals(TransactionType.DEPOSIT, item.type)
        assertEquals(30_000.0, item.total, 0.0)
        assertEquals("CASH", item.symbol)
        assertEquals("現金", item.name)
        assertEquals(1L, item.accountId)
        assertEquals(day, item.date)
        assertEquals("維持率 420% 出金", item.note)
    }

    @Test
    fun `期貨入金在核心是出金`() = runTest {
        val id = writer.insert(1L, day, FuturesCashTransferDirection.DEPOSIT, 30_001L, "")

        assertEquals(TransactionType.WITHDRAW, repository.getTransactionItemById(id)!!.type)
    }

    @Test
    fun `修改 核心那筆跟著改 已不存在時回傳 false`() = runTest {
        val id = writer.insert(1L, day, FuturesCashTransferDirection.WITHDRAW, 30_000L, "")

        assertTrue(writer.update(id, 1L, LocalDate(2026, 12, 9), FuturesCashTransferDirection.WITHDRAW, 25_000L, ""))
        assertEquals(25_000.0, repository.getTransactionItemById(id)!!.total, 0.0)

        writer.delete(id)
        assertFalse(writer.update(id, 1L, day, FuturesCashTransferDirection.WITHDRAW, 1L, ""))
        assertTrue(writer.observeExistingTransactionIds().first().isEmpty())
    }

    /** 只實作這裡用到的部分 */
    private class InMemoryTransactionRepository : TransactionRepository {
        private val items = MutableStateFlow<Map<Long, TransactionItem>>(emptyMap())
        private var nextId = 1L

        override val allAccounts: Flow<List<Account>> = emptyFlow()
        override val transactionsDesc: Flow<List<TransactionItem>> = items.map { it.values.toList() }
        override fun transactionsByAccount(accountId: Long): Flow<List<TransactionItem>> = emptyFlow()
        override fun transactionsBySymbol(accountId: Long, symbol: String): Flow<List<TransactionItem>> = emptyFlow()
        override val stockPricesFlow: Flow<Map<String, StockQuote>> = emptyFlow()

        override suspend fun upsert(item: TransactionItem) {
            items.value = items.value + (item.id to item)
        }

        override suspend fun insert(item: TransactionItem): Long {
            val id = nextId++
            items.value = items.value + (id to item.copy(id = id))
            return id
        }

        override suspend fun getTransactionItemById(id: Long): TransactionItem? = items.value[id]
        override suspend fun getPriceCache(): Map<String, StockQuote> = emptyMap()
        override suspend fun savePriceCache(priceMap: Map<String, StockQuote>) = Unit

        override suspend fun deleteTransactionById(id: Long) {
            items.value = items.value - id
        }

        override suspend fun deleteTransactionsByIds(ids: List<Long>) {
            items.value = items.value - ids.toSet()
        }

        override suspend fun upsertTransactions(items: List<TransactionItem>) = Unit
        override suspend fun applyStockMove(
            updates: List<TransactionItem>,
            inserts: List<TransactionItem>,
            deleteIds: List<Long>
        ): List<Long> = emptyList()
        override suspend fun upsertAccount(account: Account) = Unit
        override suspend fun deleteAccount(account: Account) = Unit
        override fun getAccountFlowById(id: Long): Flow<Account?> = emptyFlow()
        override suspend fun getAccountById(id: Long): Account? = null
        override suspend fun importTransactionsToNewAccount(accountName: String, items: List<TransactionItem>): Long = 0L
    }
}
