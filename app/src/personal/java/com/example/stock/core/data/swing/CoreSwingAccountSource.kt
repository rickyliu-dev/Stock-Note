package com.example.stock.core.data.swing

import android.util.Log
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.repository.AssetHistoryRepository
import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.market.MarketDataRepository
import com.example.stock.core.domain.swing.model.SwingAccount
import com.example.stock.core.domain.swing.model.SwingAccountOpening
import com.example.stock.core.domain.swing.model.SwingAccountValues
import com.example.stock.core.domain.swing.model.SwingCashFlow
import com.example.stock.core.domain.swing.model.SwingCashFlowType
import com.example.stock.core.domain.swing.repository.SwingAccountSource
import com.example.stock.core.domain.swing.repository.SwingClock
import java.math.BigDecimal
import java.math.RoundingMode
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
 * 現金與市值的算法和核心首頁相同（[GetStockInventoryUseCase]）；季末值讀核心的每日資產快照。
 */
@Singleton
class CoreSwingAccountSource @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val assetHistoryRepository: AssetHistoryRepository,
    private val marketDataRepository: MarketDataRepository,
    private val getStockInventoryUseCase: GetStockInventoryUseCase,
    private val clock: SwingClock
) : SwingAccountSource {

    override fun observeAccounts(): Flow<List<SwingAccount>> = transactionRepository.allAccounts.map { accounts ->
        accounts.map { SwingAccount(it.id, it.name, it.currency, it.isCashManagementEnabled) }
    }

    override fun observeCashFlows(accountId: Long): Flow<List<SwingCashFlow>> =
        transactionRepository.transactionsByAccount(accountId).map { items ->
            items.mapNotNull { item ->
                val type = when (item.type) {
                    TransactionType.DEPOSIT -> SwingCashFlowType.DEPOSIT
                    TransactionType.WITHDRAW -> SwingCashFlowType.WITHDRAW
                    else -> return@mapNotNull null
                }
                SwingCashFlow(item.id, item.date, type, item.total.toWholeDollars())
            }
        }

    override fun observeCurrentValues(accountId: Long): Flow<SwingAccountValues?> = combine(
        transactionRepository.getAccountFlowById(accountId),
        transactionRepository.transactionsByAccount(accountId),
        transactionRepository.stockPricesFlow
    ) { account, transactions, quotes ->
        if (account == null) return@combine null
        val result = getStockInventoryUseCase(transactions, quotes)
        val cash = if (account.isCashManagementEnabled) result.cashBalance(account.initialBalance) else 0.0
        val holdings = result.positions.values.filter { it.shares > 0 }.sumOf { it.marketValue }
        SwingAccountValues(date = clock.today(), cash = cash.toWholeDollars(), holdings = holdings.toWholeDollars())
    }.flowOn(Dispatchers.Default)

    override fun observeOpening(accountId: Long): Flow<SwingAccountOpening?> = combine(
        transactionRepository.getAccountFlowById(accountId),
        transactionRepository.transactionsByAccount(accountId)
    ) { account, transactions ->
        account?.let {
            CoreSwingAccountOpening.of(it.initialBalance, transactions) { items -> getStockInventoryUseCase.calculateBase(items) }
        }
    }.flowOn(Dispatchers.Default)

    override suspend fun valuesOnOrBefore(accountId: Long, date: LocalDate): SwingAccountValues? {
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

    override suspend fun benchmarkCloseOnOrBefore(date: LocalDate): Long? = try {
        marketDataRepository.closeOnOrBefore(date, BENCHMARK_SYMBOL)?.close
            ?.movePointRight(2)?.setScale(0, RoundingMode.HALF_UP)?.toLong()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // 0050 價格只是比較基準，抓不到就留空讓使用者手動填
        Log.w(TAG, "查 0050 收盤失敗：$date", e)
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
        const val TAG = "CoreSwingAccountSource"
        const val BENCHMARK_SYMBOL = "0050"
    }
}
