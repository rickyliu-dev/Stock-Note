package com.example.stock.core.domain.stockmove

import com.example.stock.core.data.TaiwanFinancialCalculator
import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.asset.AssetSnapshotCalculator
import com.example.stock.core.domain.asset.AssetSnapshotValues
import com.example.stock.core.domain.model.Account
import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.quote.StockQuote
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

/** 記憶體裡的核心帳本，換帳戶的測試共用；代號、金額都是編的 */
class StockMoveTestLedger : TransactionRepository {

    val inventory = GetStockInventoryUseCase(TaiwanFinancialCalculator())
    val planner = StockMovePlanner(inventory)
    private val snapshots = AssetSnapshotCalculator(inventory)

    private val accounts = MutableStateFlow(
        listOf(
            Account(id = OLD, name = "舊帳戶", isCashManagementEnabled = true),
            Account(id = NEW, name = "新帳戶", isCashManagementEnabled = true)
        )
    )
    private val items = MutableStateFlow<Map<Long, TransactionItem>>(emptyMap())
    private var nextId = 1L
    val quotes = mutableMapOf<String, StockQuote>()

    fun account(id: Long): Account = accounts.value.first { it.id == id }

    fun setAccount(account: Account) {
        accounts.value = accounts.value.filter { it.id != account.id } + account
    }

    fun setPrice(symbol: String, price: Double) {
        quotes[symbol] = StockQuote(currentPrice = price, change = 0.0, changePercent = 0.0)
    }

    fun of(accountId: Long): List<TransactionItem> = items.value.values.filter { it.accountId == accountId }.sortedBy { it.id }

    fun add(
        accountId: Long,
        type: TransactionType,
        date: LocalDate,
        total: Double = 0.0,
        symbol: String = "CASH",
        price: Double = 0.0,
        shares: Int = 0,
        fee: Double = 0.0
    ): Long {
        val id = nextId++
        items.value += id to TransactionItem(
            id = id, accountId = accountId, type = type, symbol = symbol, name = if (symbol == "CASH") "現金" else "股票$symbol",
            price = price, shares = shares, date = date, fee = fee, tax = 0.0, note = "", dividend = 0.0,
            total = if (total != 0.0) total else price * shares + fee, participatingShares = 0
        )
        return id
    }

    fun buy(accountId: Long, symbol: String, date: LocalDate, price: Double, shares: Int, fee: Double = 0.0) =
        add(accountId, TransactionType.BUY, date, symbol = symbol, price = price, shares = shares, fee = fee)

    fun sell(accountId: Long, symbol: String, date: LocalDate, price: Double, shares: Int) =
        add(accountId, TransactionType.SELL, date, symbol = symbol, price = price, shares = shares)

    /** 移動並寫入，回傳寫入前算好的內容和寫入後的紀錄 */
    suspend fun move(
        from: Long,
        to: Long,
        date: LocalDate,
        method: CostBasisMethod = CostBasisMethod.AVERAGE_COST,
        select: (TransactionItem) -> Boolean
    ): Pair<StockMovePlan, StockMoveRecord> {
        val plan = planner.plan(
            date, account(from), of(from), account(to), of(to), of(from).filter(select).map { it.id }.toSet(), quotes, method
        )
        val changes = plan.stocks.flatMap { listOf(it.sourceCash, it.targetCash) }
        val ids = applyStockMove(plan.moved + changes.flatMap { it.updated }, changes.flatMap { it.added }, changes.flatMap { it.deletedIds }).iterator()
        val record = StockMoveRecord(date, from, to, plan.stocks.map { stock ->
            StockMoveRecord.Item(
                stock.symbol, stock.name, stock.transactionIds, stock.valueOut, stock.valueIn,
                listOf(stock.sourceCash, stock.targetCash).flatMap { change -> change.added.map { ids.next() } + change.updated.map { it.id } }
            )
        })
        return plan to record
    }

    /** 某天結束時的現金，核心首頁的算法 */
    fun cash(accountId: Long, date: LocalDate = LocalDate(2099, 1, 1), method: CostBasisMethod = CostBasisMethod.AVERAGE_COST): Double =
        inventory(of(accountId).filter { it.date <= date }, method = method).cashBalance(account(accountId).initialBalance)

    /** 重算走勢圖時那一天的點 */
    fun snapshot(accountId: Long, date: LocalDate): AssetSnapshotValues = snapshots.snapshotOn(
        date = date,
        transactions = of(accountId),
        closes = quotes.mapValues { it.value.currentPrice },
        cashManagementEnabled = account(accountId).isCashManagementEnabled,
        initialBalance = account(accountId).initialBalance,
        settings = SettingsRepository.TwSettings(),
        method = CostBasisMethod.AVERAGE_COST,
        includeDividends = true
    )

    override val allAccounts: Flow<List<Account>> = accounts
    override val transactionsDesc: Flow<List<TransactionItem>> = items.map { it.values.sortedByDescending { item -> item.id } }
    override fun transactionsByAccount(accountId: Long): Flow<List<TransactionItem>> = items.map { of(accountId) }
    override fun transactionsBySymbol(accountId: Long, symbol: String): Flow<List<TransactionItem>> =
        items.map { of(accountId).filter { it.symbol == symbol } }
    override val stockPricesFlow: Flow<Map<String, StockQuote>> = MutableStateFlow(quotes)

    override suspend fun upsert(item: TransactionItem) {
        items.value += item.id to item
    }

    override suspend fun insert(item: TransactionItem): Long {
        val id = nextId++
        items.value += id to item.copy(id = id)
        return id
    }

    override suspend fun getTransactionItemById(id: Long): TransactionItem? = items.value[id]
    override suspend fun getPriceCache(): Map<String, StockQuote> = quotes
    override suspend fun savePriceCache(priceMap: Map<String, StockQuote>) = Unit
    override suspend fun deleteTransactionById(id: Long) = deleteTransactionsByIds(listOf(id))

    override suspend fun deleteTransactionsByIds(ids: List<Long>) {
        items.value -= ids.toSet()
    }

    override suspend fun upsertTransactions(items: List<TransactionItem>) = items.forEach { upsert(it) }

    override suspend fun applyStockMove(
        updates: List<TransactionItem>,
        inserts: List<TransactionItem>,
        deleteIds: List<Long>
    ): List<Long> {
        deleteTransactionsByIds(deleteIds)
        upsertTransactions(updates)
        return inserts.map { insert(it) }
    }

    override suspend fun upsertAccount(account: Account) = setAccount(account)
    override suspend fun deleteAccount(account: Account) = Unit
    override fun getAccountFlowById(id: Long): Flow<Account?> = accounts.map { list -> list.firstOrNull { it.id == id } }
    override suspend fun getAccountById(id: Long): Account? = accounts.value.firstOrNull { it.id == id }
    override suspend fun importTransactionsToNewAccount(accountName: String, items: List<TransactionItem>): Long = 0L

    companion object {
        const val OLD = 1L
        const val NEW = 2L
    }
}
