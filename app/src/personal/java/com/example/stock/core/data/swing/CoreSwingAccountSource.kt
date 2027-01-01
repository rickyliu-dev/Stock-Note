package com.example.stock.core.data.swing

import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.repository.AssetHistoryRepository
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.market.MarketDataRepository
import com.example.stock.core.domain.quote.TwSymbol
import com.example.stock.core.domain.stockmove.StockMoveLogRepository
import com.example.stock.core.domain.swing.model.SwingAccount
import com.example.stock.core.domain.swing.model.SwingAccountOpening
import com.example.stock.core.domain.swing.model.SwingAccountValues
import com.example.stock.core.domain.swing.model.SwingCashFlow
import com.example.stock.core.domain.swing.model.SwingSellCost
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import com.example.stock.core.domain.swing.repository.SwingClock
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

/**
 * 包住核心既有的 Repository／UseCase（卡 41）。核心用 Double，這裡四捨五入成新台幣元。
 * 現金、市值與預估賣出成本的算法和核心首頁相同（[GetStockInventoryUseCase]、[CoreSwingHoldings]）；季末值讀核心的每日資產快照，
 * 快照只有總額，賣出成本另外用那天的持股和收盤價算。
 */
@Singleton
class CoreSwingAccountSource @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val assetHistoryRepository: AssetHistoryRepository,
    private val marketDataRepository: MarketDataRepository,
    private val settingsRepository: SettingsRepository,
    private val getStockInventoryUseCase: GetStockInventoryUseCase,
    private val swingHoldings: CoreSwingHoldings,
    private val stockMoveLogRepository: StockMoveLogRepository,
    private val clock: SwingClock
) : SwingAccountSource {

    override fun observeAccounts(): Flow<List<SwingAccount>> = transactionRepository.allAccounts.map { accounts ->
        accounts.map { SwingAccount(it.id, it.name, it.currency, it.isCashManagementEnabled) }
    }

    override fun observeCashFlows(accountId: Long): Flow<List<SwingCashFlow>> =
        combine(
            transactionRepository.transactionsByAccount(accountId),
            stockMoveLogRepository.observeAll(),
            settingsRepository.twSettingsFlow
        ) { items, moves, settings ->
            CoreSwingCashFlows.of(accountId, items, moves) { symbol, value ->
                getStockInventoryUseCase.netSellValue(symbol, value, settings)
            }
        }

    override fun observeCurrentValues(accountId: Long): Flow<SwingAccountValues?> = combine(
        transactionRepository.getAccountFlowById(accountId),
        transactionRepository.transactionsByAccount(accountId),
        transactionRepository.stockPricesFlow,
        settingsRepository.twSettingsFlow
    ) { account, transactions, quotes, settings ->
        if (account == null) return@combine null
        val result = swingHoldings.evaluate(transactions, quotes, settings)
        val cash = if (account.isCashManagementEnabled) result.cashBalance(account.initialBalance) else 0.0
        SwingAccountValues(
            date = clock.today(),
            cash = cash.toWholeDollars(),
            holdings = swingHoldings.held(result).sumOf { it.marketValue }.toWholeDollars(),
            sellCost = SwingSellCost(swingHoldings.sellCost(result))
        )
    }.flowOn(Dispatchers.Default)

    override fun observeOpening(accountId: Long): Flow<SwingAccountOpening?> = combine(
        transactionRepository.getAccountFlowById(accountId),
        transactionRepository.transactionsByAccount(accountId),
        stockMoveLogRepository.observeAll()
    ) { account, transactions, moves ->
        account?.let {
            CoreSwingAccountOpening.of(it.initialBalance, transactions, moves, accountId) { items ->
                getStockInventoryUseCase.calculateBase(items)
            }
        }
    }.flowOn(Dispatchers.Default)

    override suspend fun snapshotOnOrBefore(accountId: Long, date: LocalDate): SwingAccountValues? {
        val target = date.toString()
        val snapshot = assetHistoryRepository.snapshots(accountId).first()
            .filter { it.date <= target }
            .maxByOrNull { it.date } ?: return null
        return SwingAccountValues(
            date = LocalDate.parse(snapshot.date),
            cash = snapshot.cashBalance.toWholeDollars(),
            holdings = (snapshot.totalAssets - snapshot.cashBalance).toWholeDollars()
        )
    }

    override suspend fun valuesOnOrBefore(accountId: Long, date: LocalDate): SwingAccountValues? {
        val snapshot = snapshotOnOrBefore(accountId, date) ?: return null
        val transactions = swingHoldings.transactionsAsOf(
            accountId,
            snapshot.date,
            transactionRepository.transactionsDesc.first(),
            stockMoveLogRepository.observeAll().first()
        )
        val settings = settingsRepository.twSettingsFlow.first()
        val symbols = swingHoldings.held(swingHoldings.evaluate(transactions, emptyMap(), settings)).map { it.symbol }
        return snapshot.copy(sellCost = swingHoldings.sellCostAt(transactions, closesOn(snapshot.date, symbols), settings))
    }

    /** 交易代號 → 那天（停牌時往前找）的收盤價；查不到的不放。沒有網路時後面的不再一檔一檔試 */
    private suspend fun closesOn(date: LocalDate, symbols: List<String>): Map<String, Double> = buildMap {
        for (symbol in symbols) {
            val code = TwSymbol.code(symbol) ?: continue
            try {
                marketDataRepository.closeOnOrBefore(date, code)?.close?.let { put(symbol, it.toDouble()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logger.log(Level.WARNING, "查收盤失敗：$date $code", e)
                break
            }
        }
    }

    override suspend fun benchmarkCloseOnOrBefore(date: LocalDate): Long? = try {
        marketDataRepository.closeOnOrBefore(date, BENCHMARK_SYMBOL)?.close
            ?.movePointRight(2)?.setScale(0, RoundingMode.HALF_UP)?.toLong()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // 0050 價格只是比較基準，抓不到就留空讓使用者手動填
        logger.log(Level.WARNING, "查 0050 收盤失敗：$date", e)
        null
    }

    override suspend fun addWithdrawal(accountId: Long, date: LocalDate, amount: Long, note: String): Long =
        transactionRepository.insert(
            TransactionItem(
                id = 0L,
                accountId = accountId,
                type = TransactionType.WITHDRAW,
                symbol = "",
                name = "",
                price = 0.0,
                shares = 0,
                date = date,
                fee = 0.0,
                tax = 0.0,
                note = note,
                dividend = 0.0,
                total = amount.toDouble(),
                participatingShares = 0
            )
        )

    override suspend fun deleteTransaction(transactionId: Long) {
        transactionRepository.deleteTransactionById(transactionId)
    }

    private fun Double.toWholeDollars(): Long =
        BigDecimal.valueOf(this).setScale(0, RoundingMode.HALF_UP).toLong()

    private companion object {
        val logger: Logger = Logger.getLogger("CoreSwingAccountSource")
        const val BENCHMARK_SYMBOL = "0050"
    }
}
