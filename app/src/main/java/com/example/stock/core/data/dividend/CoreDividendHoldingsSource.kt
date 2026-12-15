package com.example.stock.core.data.dividend

import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.dividend.model.DividendHolding
import com.example.stock.core.domain.dividend.model.DividendRecord
import com.example.stock.core.domain.dividend.repository.DividendHoldingsSource
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.repository.TransactionRepository
import java.math.BigDecimal
import java.math.RoundingMode
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * 現貨配息提醒的持股（2026-12-15，Basic、Pro 共用）。和避險的 CoreSpotHoldingsSource 同一個做法：
 * 所有交易依帳戶分組丟給核心的 [GetStockInventoryUseCase]，不修改核心。只看新台幣帳戶，同一檔跨帳戶加總。
 * 只需要股數，所以不帶報價。
 */
@Singleton
class CoreDividendHoldingsSource @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val getStockInventoryUseCase: GetStockInventoryUseCase
) : DividendHoldingsSource {

    override fun observeHoldings(): Flow<List<DividendHolding>> = combine(
        transactionRepository.transactionsDesc,
        transactionRepository.allAccounts
    ) { transactions, accounts ->
        val twdAccounts = accounts.filter { it.currency == TWD }.map { it.id }.toSet()
        transactions
            .filter { it.accountId in twdAccounts }
            .groupBy { it.accountId }
            .values
            .flatMap { accountTransactions -> getStockInventoryUseCase(accountTransactions).positions.values }
            .groupBy { it.symbol }
            .mapNotNull { (symbol, positions) ->
                // 核心用 Double；valueOf 走十進位字串，再四捨五入吃掉分割、減資留下的浮點殘值
                val shares = positions
                    .fold(BigDecimal.ZERO) { sum, p -> sum + BigDecimal.valueOf(p.shares) }
                    .setScale(SHARES_SCALE, RoundingMode.HALF_UP)
                if (shares.signum() <= 0) null else DividendHolding(symbol, shares.stripTrailingZeros())
            }
    }.flowOn(Dispatchers.Default)

    override fun observeDividendRecords(): Flow<List<DividendRecord>> =
        transactionRepository.transactionsDesc.map { transactions ->
            transactions
                .filter { it.type == TransactionType.DIVIDEND }
                .map { DividendRecord(symbol = it.symbol, date = it.date) }
        }

    private companion object {
        const val TWD = "TWD"
        const val SHARES_SCALE = 6
    }
}
