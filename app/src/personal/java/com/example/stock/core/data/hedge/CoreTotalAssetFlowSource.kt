package com.example.stock.core.data.hedge

import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.domain.totalasset.TotalAssetFlow
import com.example.stock.core.domain.totalasset.TotalAssetFlowKind
import com.example.stock.core.domain.totalasset.TotalAssetFlowSource
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

/**
 * 從核心的交易紀錄整理出各帳戶的入出金（2026-12-18，整體資產「扣掉入出金」用），不改核心。
 * 算法見 [CoreTotalAssetFlowMapper]。
 */
@Singleton
class CoreTotalAssetFlowSource @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val getStockInventoryUseCase: GetStockInventoryUseCase
) : TotalAssetFlowSource {

    override fun observeAccountFlows(): Flow<List<TotalAssetFlow>> = combine(
        transactionRepository.transactionsDesc,
        transactionRepository.allAccounts
    ) { transactions, accounts ->
        val byAccount = transactions.groupBy { it.accountId }
        accounts.flatMap { account ->
            CoreTotalAssetFlowMapper.flows(
                accountId = account.id,
                cashManaged = account.isCashManagementEnabled,
                initialBalance = account.initialBalance,
                transactions = byAccount[account.id].orEmpty(),
                baseOf = { getStockInventoryUseCase.calculateBase(it) }
            )
        }.sortedBy { it.date }
    }.flowOn(Dispatchers.Default)
}

/**
 * 一個帳戶的入出金（2026-12-18）。
 *
 * - 有開現金管理：入金 +、出金 −；「調整」把餘額直接改掉，改掉的差額也算（例如沒記入金、直接把餘額調成實際數字）。
 *   買賣股、股息只是帳戶裡現金和股票互換，不算。
 * - 沒開現金管理：整體資產只算到股票，買股的錢是從外面來的（+），賣出、股息、減資退款的錢拿出去了（−）。
 *   金額和核心算 XIRR 的現金流相同（含手續費、稅）。
 */
object CoreTotalAssetFlowMapper {

    /** 調整差額小於這個（元）當作沒變，不列 */
    private const val MIN_ADJUSTMENT = 0.5

    fun flows(
        accountId: Long,
        cashManaged: Boolean,
        initialBalance: Double,
        transactions: List<TransactionItem>,
        baseOf: (List<TransactionItem>) -> GetStockInventoryUseCase.BaseCalculation
    ): List<TotalAssetFlow> {
        val sorted = transactions.sortedWith(compareBy<TransactionItem> { it.date }.thenBy { it.id })
        if (!cashManaged) {
            return baseOf(sorted).investmentFlows.map {
                TotalAssetFlow(it.date, (-it.amount).roundToLong(), TotalAssetFlowKind.NO_CASH_TRADE, accountId)
            }
        }
        return sorted.mapIndexedNotNull { index, trade ->
            when (trade.type) {
                TransactionType.DEPOSIT ->
                    TotalAssetFlow(trade.date, trade.total.roundToLong(), TotalAssetFlowKind.CASH, accountId)
                TransactionType.WITHDRAW ->
                    TotalAssetFlow(trade.date, (-trade.total).roundToLong(), TotalAssetFlowKind.CASH, accountId)
                TransactionType.ADJUSTMENT -> {
                    // 調整前的餘額：和核心同一套算法（上一次調整的餘額或初始餘額，加上之後的現金流）
                    val before = baseOf(sorted.subList(0, index))
                    val balanceBefore = (before.cashResetBalance ?: initialBalance) + before.totalCashFlow
                    val delta = trade.total - balanceBefore
                    if (abs(delta) < MIN_ADJUSTMENT) null
                    else TotalAssetFlow(trade.date, delta.roundToLong(), TotalAssetFlowKind.ADJUSTMENT, accountId)
                }
                else -> null
            }
        }
    }
}
