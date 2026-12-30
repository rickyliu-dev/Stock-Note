package com.example.stock.core.data.swing

import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.stockmove.StockMoveLog
import com.example.stock.core.domain.stockmove.allCashEntryIds
import com.example.stock.core.domain.stockmove.idsMovedInto
import com.example.stock.core.domain.swing.calc.SwingQuarterCalendar
import com.example.stock.core.domain.swing.model.SwingAccountOpening
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 從核心的交易看出帳戶從哪天、用多少錢開始（2026-12-30），規則見 [SwingAccountOpening]。
 *
 * 開戶的錢有三種記法，都只能算一次：初始餘額（這裡）、入金（算在當季新投入資金 C）、
 * 用「調整」直接把餘額設成那個數字（C 不算調整，所以在這裡補上差額，不然會整筆被當成獲利）。
 *
 * 從別的帳戶移進來的股票帶著原本的買進日期（2026-12-30），但這個帳戶是移進來那天才有它，
 * 所以那些交易和補的現金紀錄都不看，改用移入的日期；市值算在 C。
 */
object CoreSwingAccountOpening {

    private val CASH_TYPES = setOf(TransactionType.DEPOSIT, TransactionType.WITHDRAW, TransactionType.ADJUSTMENT)

    /** @param baseOf 核心算現金流的同一套算法 */
    fun of(
        initialBalance: Double,
        transactions: List<TransactionItem>,
        moves: List<StockMoveLog> = emptyList(),
        accountId: Long = transactions.firstOrNull()?.accountId ?: 0L,
        baseOf: (List<TransactionItem>) -> GetStockInventoryUseCase.BaseCalculation
    ): SwingAccountOpening? {
        if (transactions.isEmpty()) return null
        val movedInto = moves.idsMovedInto(accountId)
        val moveEntryIds = moves.allCashEntryIds()
        // 自己的股票移出去時補的現金紀錄要留著：它的日期就是原本買賣的日期，金額也剛好代替那筆買賣
        val ownEntryIds = moves.filter { it.sourceAccountId == accountId && it.transactionIds.any { id -> id !in movedInto } }
            .allCashEntryIds()
        val sorted = transactions
            .filter { it.id !in movedInto && (it.id !in moveEntryIds || it.id in ownEntryIds) }
            .sortedWith(compareBy<TransactionItem> { it.date }.thenBy { it.id })
        val firstMoveIn = moves.filter { it.targetAccountId == accountId }.minOfOrNull { it.date }
        val start = listOfNotNull(sorted.firstOrNull()?.date, firstMoveIn).minOrNull() ?: return null
        val index = sorted.indexOfFirst { it.type in CASH_TYPES && it.id !in moveEntryIds }
        val firstCash = sorted.getOrNull(index)
        val isOpeningAdjustment = firstCash?.type == TransactionType.ADJUSTMENT &&
            SwingQuarterCalendar.quarterOf(firstCash.date) == SwingQuarterCalendar.quarterOf(start)
        // 調整後的餘額 − 調整前的現金流（例如先記了買進）＝ 開始時的錢
        val capital = if (firstCash != null && isOpeningAdjustment) {
            firstCash.total - baseOf(sorted.subList(0, index)).totalCashFlow
        } else {
            initialBalance
        }
        return SwingAccountOpening(start, BigDecimal.valueOf(capital).setScale(0, RoundingMode.HALF_UP).toLong())
    }
}
