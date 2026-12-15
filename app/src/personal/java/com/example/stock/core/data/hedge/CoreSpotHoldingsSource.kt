package com.example.stock.core.data.hedge

import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.domain.FinancialCalculator
import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.hedge.model.SpotAccount
import com.example.stock.core.domain.hedge.model.SpotDividendRecord
import com.example.stock.core.domain.hedge.model.SpotHolding
import com.example.stock.core.domain.hedge.model.SpotTrade
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import com.example.stock.core.data.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 包住核心既有的 Repository／UseCase，向核心取「所有帳戶」的持股與現價。
 *
 * 核心沒有現成的跨帳戶庫存查詢，但 [TransactionRepository.transactionsDesc] 是所有帳戶的交易，
 * 依 accountId 分組後各自丟給 [GetStockInventoryUseCase] 就能得到每個帳戶的持股，不需要修改核心。
 * 現價來自核心的報價快取；沒有報價時核心回傳平均成本，照用。
 *
 * 持股的計算要跑過所有帳戶的整份交易紀錄，所以用 shareIn 讓週檢視頁、標的頁、記錄再平衡等同時訂閱的地方
 * 共用同一份結果，不要每個訂閱者各算一次。
 *
 * 卡 29：現金餘額也從同一份計算取（[GetStockInventoryUseCase.Result.cashBalance]，和核心首頁相同），
 * 每個帳戶只算一次，同時給持股與現金用。
 */
@Singleton
class CoreSpotHoldingsSource @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val getStockInventoryUseCase: GetStockInventoryUseCase,
    private val financialCalculator: FinancialCalculator,
    @ApplicationScope appScope: CoroutineScope
) : SpotHoldingsSource {

    private val accounts: Flow<List<SpotAccount>> =
        transactionRepository.allAccounts
            .map { accounts ->
                accounts.map {
                    SpotAccount(id = it.id, name = it.name, currency = it.currency, cashManagementEnabled = it.isCashManagementEnabled)
                }
            }
            .shareIn(appScope, SharingStarted.WhileSubscribed(SHARE_TIMEOUT_MS), replay = 1)

    /** 每個帳戶跑一次核心的計算，持股與現金共用 */
    private val perAccount: Flow<PerAccount> = combine(
        transactionRepository.transactionsDesc,
        transactionRepository.stockPricesFlow,
        transactionRepository.allAccounts
    ) { transactions, quotes, accounts ->
        PerAccount(
            accounts = accounts.map { AccountInfo(it.id, it.currency, it.initialBalance, it.isCashManagementEnabled) },
            results = transactions.groupBy { it.accountId }
                .mapValues { (_, accountTransactions) -> getStockInventoryUseCase(accountTransactions, quotes) }
        )
    }
        .flowOn(Dispatchers.Default)
        .shareIn(appScope, SharingStarted.WhileSubscribed(SHARE_TIMEOUT_MS), replay = 1)

    private val holdings: Flow<List<SpotHolding>> = perAccount.map { data ->
        val currencyByAccount = data.accounts.associate { it.id to it.currency }
        data.results
            .flatMap { (accountId, result) ->
                // 現金交易（入金、出金、調整）不會產生持股項目，所以這裡不會出現現金
                result.positions.values
                    .mapNotNull { position ->
                        // 核心用 Double；valueOf 走十進位字串，不會把 117.6 變成 117.59999…
                        // 分割、減資後的股數可能留下極小的浮點殘值，先四捨五入再判斷是否還有持股
                        val shares = BigDecimal.valueOf(position.shares).setScale(SHARES_SCALE, RoundingMode.HALF_UP)
                        if (shares.signum() <= 0) return@mapNotNull null
                        SpotHolding(
                            accountId = accountId,
                            symbol = position.symbol,
                            name = position.name,
                            shares = shares.stripTrailingZeros(),
                            price = BigDecimal.valueOf(position.currentPrice),
                            currency = currencyByAccount[accountId] ?: SpotHolding.HEDGE_CURRENCY
                        )
                    }
            }
    }

    /** 沒有交易的帳戶不在 results 裡，現金就是初始餘額，所以從帳戶清單出發 */
    private val cashBalances: Flow<Map<Long, BigDecimal>> = perAccount.map { data ->
        data.accounts
            .filter { it.cashManagementEnabled }
            .associate { account ->
                val balance = data.results[account.id]?.cashBalance(account.initialBalance) ?: account.initialBalance
                account.id to BigDecimal.valueOf(balance)
            }
    }

    override fun observeAccounts(): Flow<List<SpotAccount>> = accounts

    override fun observeHoldings(): Flow<List<SpotHolding>> = holdings

    override fun observeCashBalances(): Flow<Map<Long, BigDecimal>> = cashBalances

    override fun observeQuotePrices(): Flow<Map<String, BigDecimal>> =
        transactionRepository.stockPricesFlow.map { quotes ->
            quotes
                .filterValues { it.currentPrice > 0.0 }
                .mapValues { (_, quote) -> BigDecimal.valueOf(quote.currentPrice) }
        }

    /** 卡 55：金額的算法見 [CoreSpotTradeMapper] */
    override fun observeTrades(): Flow<List<SpotTrade>> = combine(
        transactionRepository.transactionsDesc,
        transactionRepository.allAccounts
    ) { transactions, accounts ->
        val currencyByAccount = accounts.associate { it.id to it.currency }
        transactions.mapNotNull { trade ->
            val currency = currencyByAccount[trade.accountId] ?: return@mapNotNull null
            CoreSpotTradeMapper.toSpotTrade(trade, currency, financialCalculator)
        }
    }.flowOn(Dispatchers.Default)

    /** 配息提醒（2026-12-15）：記過的現金股息，除息日之後記過就不再提醒 */
    override fun observeDividendRecords(): Flow<List<SpotDividendRecord>> =
        transactionRepository.transactionsDesc.map { transactions ->
            transactions
                .filter { it.type == TransactionType.DIVIDEND }
                .map { SpotDividendRecord(symbol = it.symbol, date = it.date) }
        }

    private class AccountInfo(
        val id: Long,
        val currency: String,
        val initialBalance: Double,
        val cashManagementEnabled: Boolean
    )

    private class PerAccount(
        val accounts: List<AccountInfo>,
        val results: Map<Long, GetStockInventoryUseCase.Result>
    )

    private companion object {
        /** 最後一個訂閱者離開後保留幾秒，切換避險頁之間不用重算 */
        const val SHARE_TIMEOUT_MS = 5_000L

        /** 股數保留的小數位數：足夠區分零股，又能吃掉浮點殘值 */
        const val SHARES_SCALE = 6
    }
}
