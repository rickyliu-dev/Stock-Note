package com.example.stock.core.data.model

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    // --- 帳戶相關 ---
    @Query("SELECT * FROM accounts")
    fun getAllAccounts(): Flow<List<AccountEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: AccountEntity): Long

    @Upsert
    suspend fun upsertAccount(account: AccountEntity): Long

    @Delete
    suspend fun deleteAccount(account: AccountEntity)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteAccountById(id: Long)

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getAccountById(id: Long): AccountEntity?

    @Query("SELECT * FROM accounts WHERE id = :id")
    fun getAccountFlowById(id: Long): Flow<AccountEntity?>

    // --- 交易相關 ---
    @Query("SELECT * FROM transactions WHERE accountId = :accountId ORDER BY date DESC, id DESC")
    fun getTransactionsByAccount(accountId: Long): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE accountId = :accountId AND symbol = :symbol ORDER BY date DESC, id DESC")
    fun getTransactionsBySymbol(accountId: Long, symbol: String): Flow<List<Transaction>>

    @Upsert
    suspend fun upsertTransactions(transactions: List<Transaction>)

    // 給清單用的：最新日期在最上面
    @Query("SELECT * FROM transactions ORDER BY date DESC, id DESC")
    fun getAllTransactions(): Flow<List<Transaction>>

    // 給資產曲線計算用的：最早日期在最前面
    @Query("SELECT * FROM transactions ORDER BY date ASC, id ASC")
    fun getAllTransactionsAsc(): Flow<List<Transaction>>

    @Upsert
    suspend fun upsertTransaction(transaction: Transaction)

    /** 新增一筆交易並回傳新的 id（id 必須是 0，由資料庫產生） */
    @Insert
    suspend fun insertTransaction(transaction: Transaction): Long

    @Delete
    suspend fun deleteTransaction(transaction: Transaction)

    // 自動計算總資產
    @Query("SELECT SUM(price * shares) FROM transactions WHERE type = 'BUY'")
    fun getTotalMarketValue(): Flow<Double?>

    // 一次性取得所有清單（不使用 Flow）
    @Query("SELECT * FROM transactions")
    suspend fun getAllTransactionsList(): List<Transaction>

    // 存入股價 (如果代號一樣就覆蓋更新現價)
    @Upsert
    suspend fun insertStockPrices(prices: List<StockPriceEntity>)

    // 讀取所有股價
    @Query("SELECT * FROM stock_prices")
    suspend fun getAllCachedPrices(): List<StockPriceEntity>

    @Query("SELECT * FROM stock_prices")
    fun getAllCachedPricesFlow(): Flow<List<StockPriceEntity>>

    // 根據ID取得對應的交易資料
    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getTransactionById(id: Long): Transaction?

    // 單筆刪除 (給編輯頁面用)
    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteById(id: Long)

    // 批次刪除 (給長按多選用)
    @Query("DELETE FROM transactions WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    /** 股票換帳戶：改帳戶、補現金紀錄一起成功或一起失敗；回傳 [inserts] 的新 id，順序相同 */
    @androidx.room.Transaction
    suspend fun applyStockMove(updates: List<Transaction>, inserts: List<Transaction>, deleteIds: List<Long>): List<Long> {
        deleteByIds(deleteIds)
        upsertTransactions(updates)
        return inserts.map { insertTransaction(it) }
    }
}
