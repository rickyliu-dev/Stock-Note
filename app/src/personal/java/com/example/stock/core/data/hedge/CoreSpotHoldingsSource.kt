package com.example.stock.core.data.hedge

import com.example.stock.core.data.repository.TransactionRepository
import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.hedge.model.SpotAccount
import com.example.stock.core.domain.hedge.model.SpotHolding
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import com.example.stock.di.ApplicationScope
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
 */
@Singleton
class CoreSpotHoldingsSource @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val getStockInventoryUseCase: GetStockInventoryUseCase,
    @ApplicationScope appScope: CoroutineScope
) : SpotHoldingsSource {

    private val accounts: Flow<List<SpotAccount>> =
        transactionRepository.allAccounts
            .map { accounts -> accounts.map { SpotAccount(id = it.id, name = it.name, currency = it.currency) } }
            .shareIn(appScope, SharingStarted.WhileSubscribed(SHARE_TIMEOUT_MS), replay = 1)

    private val holdings: Flow<List<SpotHolding>> = combine(
        transactionRepository.transactionsDesc,
        transactionRepository.stockPricesFlow,
        transactionRepository.allAccounts
    ) { transactions, quotes, accounts ->
        val currencyByAccount = accounts.associate { it.id to it.currency }
        transactions
            .groupBy { it.accountId }
            .flatMap { (accountId, accountTransactions) ->
                // 現金交易（入金、出金、調整）不會產生持股項目，所以這裡不會出現現金
                getStockInventoryUseCase(accountTransactions, quotes).positions.values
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
        .flowOn(Dispatchers.Default)
        .shareIn(appScope, SharingStarted.WhileSubscribed(SHARE_TIMEOUT_MS), replay = 1)

    override fun observeAccounts(): Flow<List<SpotAccount>> = accounts

    override fun observeHoldings(): Flow<List<SpotHolding>> = holdings

    override fun observeQuotePrices(): Flow<Map<String, BigDecimal>> =
        transactionRepository.stockPricesFlow.map { quotes ->
            quotes
                .filterValues { it.currentPrice > 0.0 }
                .mapValues { (_, quote) -> BigDecimal.valueOf(quote.currentPrice) }
        }

    private companion object {
        /** 最後一個訂閱者離開後保留幾秒，切換避險頁之間不用重算 */
        const val SHARE_TIMEOUT_MS = 5_000L

        /** 股數保留的小數位數：足夠區分零股，又能吃掉浮點殘值 */
        const val SHARES_SCALE = 6
    }
}
