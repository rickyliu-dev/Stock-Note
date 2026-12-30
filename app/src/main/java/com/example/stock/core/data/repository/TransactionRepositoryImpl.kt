package com.example.stock.core.data.repository

import com.example.stock.core.domain.quote.StockQuote
import com.example.stock.core.data.model.AccountEntity
import com.example.stock.core.data.model.AccountMapper
import com.example.stock.core.domain.model.Account
import com.example.stock.core.data.model.StockPriceEntity
import com.example.stock.core.data.model.Transaction
import com.example.stock.core.data.model.TransactionDao
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.data.model.TransactionMapper
import com.example.stock.core.data.ApplicationScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.domain.asset.AssetHistoryStaleRepository
import com.example.stock.core.domain.asset.AssetStaleDates
import com.example.stock.core.domain.model.TransactionType

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val transactionDao: TransactionDao,
    @ApplicationScope private val appScope: CoroutineScope,
    private val staleRepository: AssetHistoryStaleRepository
) : TransactionRepository {
    // 取得所有帳戶
    override val allAccounts: Flow<List<Account>> = transactionDao.getAllAccounts()
        .map { list -> list.map(AccountMapper::toDomain) }

    init {
        appScope.launch { ensureDefaultAccount() }
    }

    private suspend fun ensureDefaultAccount() {
        if (transactionDao.getAllAccounts().first().isEmpty()) {
            transactionDao.upsertAccount(
                AccountEntity(id = 1L, name = "預設帳戶", currency = "TWD")
            )
        }
    }

    // 取得所有帳戶的交易記錄 (目前只用於匯出)，並透過 Mapper 轉為 UI Model
    override val transactionsDesc: Flow<List<TransactionItem>> = transactionDao.getAllTransactions()
        .toItems()

    override fun transactionsByAccount(accountId: Long): Flow<List<TransactionItem>> =
        transactionDao.getTransactionsByAccount(accountId).toItems()

    override fun transactionsBySymbol(accountId: Long, symbol: String): Flow<List<TransactionItem>> =
        transactionDao.getTransactionsBySymbol(accountId, symbol).toItems()

    private fun Flow<List<Transaction>>.toItems(): Flow<List<TransactionItem>> =
        map { list -> list.map { TransactionMapper.toItem(it) } }
            .flowOn(Dispatchers.Default)

    override val stockPricesFlow: Flow<Map<String, StockQuote>> = transactionDao.getAllCachedPricesFlow()
        .map { entities ->
            entities.associate { entity ->
                entity.symbol to StockQuote(
                    currentPrice = entity.price,
                    change = entity.change,
                    changePercent = entity.changePercent
                )
            }
        }

    override suspend fun upsert(item: TransactionItem) {
        val before = if (item.id != 0L) itemBeforeChange(item.id) else null
        transactionDao.upsertTransaction(TransactionMapper.toEntity(item))
        markAssetHistoryStale(listOfNotNull(before, item))
    }

    override suspend fun insert(item: TransactionItem): Long {
        require(item.id == 0L) { "新增交易的 id 必須是 0：${item.id}" }
        val id = transactionDao.insertTransaction(TransactionMapper.toEntity(item))
        markAssetHistoryStale(listOf(item.copy(id = id)))
        return id
    }

    /** 改動前的那筆（改日期時舊日期也要算過期）；讀不到就略過，不影響寫入 */
    private suspend fun itemBeforeChange(id: Long): TransactionItem? =
        runCatching { getTransactionItemById(id) }.getOrNull()

    /**
     * 交易改動後記下資產走勢從哪天起過期（2026-12-18 使用者決定：只提醒，不自動重算）。
     * 只是提醒用，出錯時略過，不能讓交易寫入失敗。
     */
    private suspend fun markAssetHistoryStale(changed: List<TransactionItem>) {
        runCatching {
            changed.groupBy { it.accountId }.forEach { (accountId, items) ->
                val accountTransactions = if (items.any { it.type == TransactionType.ADJUSTMENT }) {
                    transactionDao.getTransactionsByAccount(accountId).first().map { TransactionMapper.toItem(it) }
                } else null
                AssetStaleDates.affectedFrom(items, accountTransactions)
                    ?.let { staleRepository.markStale(accountId, it) }
            }
        }
    }

    override suspend fun getTransactionItemById(id: Long): TransactionItem? {
        return transactionDao.getTransactionById(id)?.let { TransactionMapper.toItem(it) }
    }

    // 1. 讀取快取：把 List<Entity> 轉成 Map 方便 UI 使用
    override suspend fun getPriceCache(): Map<String, StockQuote> {
        return transactionDao.getAllCachedPrices().associate { entity ->
            val quote = StockQuote(
                currentPrice = entity.price,
                change = entity.change,
                changePercent = entity.changePercent
            )
            entity.symbol to quote
        }
    }

    // 2. 儲存快取：把 Map 轉回 Entity 存入資料庫
    override suspend fun savePriceCache(priceMap: Map<String, StockQuote>) {
        val entities = priceMap.map { (symbol, stockQuote) ->
            StockPriceEntity(symbol = symbol, price = stockQuote.currentPrice, change = stockQuote.change, changePercent = stockQuote.changePercent)
        }
        transactionDao.insertStockPrices(entities)
    }

    override suspend fun deleteTransactionById(id: Long) {
        val before = itemBeforeChange(id)
        transactionDao.deleteById(id)
        markAssetHistoryStale(listOfNotNull(before))
    }

    override suspend fun deleteTransactionsByIds(ids: List<Long>) {
        val before = ids.mapNotNull { itemBeforeChange(it) }
        transactionDao.deleteByIds(ids)
        markAssetHistoryStale(before)
    }

    override suspend fun upsertTransactions(items: List<TransactionItem>) {
        val before = items.filter { it.id != 0L }.mapNotNull { itemBeforeChange(it.id) }
        transactionDao.upsertTransactions(items.map { TransactionMapper.toEntity(it) })
        markAssetHistoryStale(before + items)
    }

    override suspend fun applyStockMove(
        updates: List<TransactionItem>,
        inserts: List<TransactionItem>,
        deleteIds: List<Long>
    ): List<Long> {
        require(inserts.all { it.id == 0L }) { "新增交易的 id 必須是 0" }
        // 移動前後的帳戶都要算過期
        val before = (updates.map { it.id } + deleteIds).mapNotNull { itemBeforeChange(it) }
        val ids = transactionDao.applyStockMove(
            updates = updates.map { TransactionMapper.toEntity(it) },
            inserts = inserts.map { TransactionMapper.toEntity(it) },
            deleteIds = deleteIds
        )
        markAssetHistoryStale(before + updates + inserts.zip(ids) { item, id -> item.copy(id = id) })
        return ids
    }

    override suspend fun upsertAccount(account: Account) {
        transactionDao.upsertAccount(AccountMapper.toEntity(account))
    }

    override suspend fun deleteAccount(account: Account) {
        transactionDao.deleteAccount(AccountMapper.toEntity(account))
    }

    override fun getAccountFlowById(id: Long): Flow<Account?> {
        return transactionDao.getAccountFlowById(id).map { it?.let(AccountMapper::toDomain) }
    }

    override suspend fun getAccountById(id: Long): Account? {
        return transactionDao.getAccountById(id)?.let(AccountMapper::toDomain)
    }

    override suspend fun importTransactionsToNewAccount(accountName: String, items: List<TransactionItem>): Long {
        val newAccountId = transactionDao.insertAccount(
            AccountEntity(
                name = accountName,
                currency = "TWD"
            )
        )

        val entities = items.map {
            TransactionMapper.toEntity(it.copy(accountId = newAccountId))
        }
        transactionDao.upsertTransactions(entities)
        return newAccountId
    }
}