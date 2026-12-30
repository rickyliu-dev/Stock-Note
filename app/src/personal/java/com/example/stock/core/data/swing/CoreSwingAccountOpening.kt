package com.example.stock.core.data.swing

import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.swing.calc.SwingQuarterCalendar
import com.example.stock.core.domain.swing.model.SwingAccountOpening
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 從核心的交易看出帳戶從哪天、用多少錢開始（2026-12-30），規則見 [SwingAccountOpening]。
 *
 * 開戶的錢有三種記法，都只能算一次：初始餘額（這裡）、入金（算在當季新投入資金 C）、
 * 用「調整」直接把餘額設成那個數字（C 不算調整，所以在這裡補上差額，不然會整筆被當成獲利）。
 */
object CoreSwingAccountOpening {

    private val CASH_TYPES = setOf(TransactionType.DEPOSIT, TransactionType.WITHDRAW, TransactionType.ADJUSTMENT)

    /** @param baseOf 核心算現金流的同一套算法 */
    fun of(
        initialBalance: Double,
        transactions: List<TransactionItem>,
        baseOf: (List<TransactionItem>) -> GetStockInventoryUseCase.BaseCalculation
    ): SwingAccountOpening? {
        val sorted = transactions.sortedWith(compareBy<TransactionItem> { it.date }.thenBy { it.id })
        val start = sorted.firstOrNull()?.date ?: return null
        val index = sorted.indexOfFirst { it.type in CASH_TYPES }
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
