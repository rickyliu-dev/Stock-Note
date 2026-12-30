package com.example.stock.core.domain.repository

import com.example.stock.core.domain.quote.StockQuote
import com.example.stock.core.domain.model.Account
import com.example.stock.core.domain.model.StockDetail
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.SearchRegion
import kotlinx.coroutines.flow.Flow

interface TransactionRepository {
    val allAccounts: Flow<List<Account>>
    val transactionsDesc: Flow<List<TransactionItem>>
    fun transactionsByAccount(accountId: Long): Flow<List<TransactionItem>>
    fun transactionsBySymbol(accountId: Long, symbol: String): Flow<List<TransactionItem>>
    val stockPricesFlow: Flow<Map<String, StockQuote>>

    suspend fun upsert(item: TransactionItem)

    /** 新增一筆交易並回傳資料庫產生的 id；item.id 必須是 0 */
    suspend fun insert(item: TransactionItem): Long
    suspend fun getTransactionItemById(id: Long): TransactionItem?
    suspend fun getPriceCache(): Map<String, StockQuote>
    suspend fun savePriceCache(priceMap: Map<String, StockQuote>)
    suspend fun deleteTransactionById(id: Long)
    suspend fun deleteTransactionsByIds(ids: List<Long>)
    suspend fun upsertTransactions(items: List<TransactionItem>)

    /**
     * 股票換帳戶（2026-12-30）：[updates] 是換好帳戶的交易和改過金額的現金紀錄，[inserts] 是新補的現金紀錄（id 必須是 0），
     * 全部在同一個 transaction 寫入。
     * @return [inserts] 的新 id，順序相同
     */
    suspend fun applyStockMove(updates: List<TransactionItem>, inserts: List<TransactionItem>, deleteIds: List<Long>): List<Long>
    suspend fun upsertAccount(account: Account)
    suspend fun deleteAccount(account: Account)
    fun getAccountFlowById(id: Long): Flow<Account?>
    suspend fun getAccountById(id: Long): Account?
    suspend fun importTransactionsToNewAccount(accountName: String, items: List<TransactionItem>): Long
}