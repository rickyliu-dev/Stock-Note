package com.example.stock.core.data.swing

import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.stockmove.StockMoveLog
import com.example.stock.core.domain.stockmove.allCashEntryIds
import com.example.stock.core.domain.swing.model.SwingCashFlow
import com.example.stock.core.domain.swing.model.SwingCashFlowType
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs

/**
 * 從核心的交易整理出季結算看的資金進出（卡 41）：入金、出金，加上換帳戶的股票（2026-12-30）。
 *
 * 換帳戶時核心在原本的交易日補了入金／出金，那只是讓現金維持原樣，不是真的有錢進出，要跳過；
 * 改成在移動那天照市值（先扣預估賣出成本，和庫存價值 G 一致）算移入或移出。這樣已經結算的季不會變，移走的股票也不會被看成虧損、移進來的不會被看成獲利。
 */
object CoreSwingCashFlows {

    /** @param netSellValue (代號, 市值) → 扣掉預估賣出手續費與證交稅後的淨額，核心首頁預扣的同一套算法 */
    fun of(
        accountId: Long,
        transactions: List<TransactionItem>,
        moves: List<StockMoveLog>,
        netSellValue: (String, Double) -> Double
    ): List<SwingCashFlow> {
        val skippedIds = moves.allCashEntryIds()
        val cash = transactions.filter { it.id !in skippedIds }.mapNotNull { item ->
            val type = when (item.type) {
                TransactionType.DEPOSIT -> SwingCashFlowType.DEPOSIT
                TransactionType.WITHDRAW -> SwingCashFlowType.WITHDRAW
                else -> return@mapNotNull null
            }
            SwingCashFlow(item.id, item.date, type, BigDecimal.valueOf(item.total).setScale(0, RoundingMode.HALF_UP).toLong())
        }
        val stocks = moves.mapNotNull { move ->
            val flow = move.flowOf(accountId)
            if (flow == 0L) return@mapNotNull null
            SwingCashFlow(
                transactionId = NO_TRANSACTION,
                date = move.date,
                type = if (flow > 0L) SwingCashFlowType.DEPOSIT else SwingCashFlowType.WITHDRAW,
                amount = BigDecimal.valueOf(netSellValue(move.symbol, abs(flow).toDouble())).setScale(0, RoundingMode.HALF_UP).toLong(),
                isStockMove = true
            )
        }
        return cash + stocks
    }

    private const val NO_TRANSACTION = 0L
}
