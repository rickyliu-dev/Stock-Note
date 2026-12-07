package com.example.stock.core.domain

import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/**
 * 持有天數：從這一輪持有的開始日算到今天
 * 這一輪的開始日＝股數從 0 變成大於 0 的那筆買進 (中途全部賣光就重新起算)
 */
object HoldingDaysCalculator {

    private const val EPSILON = 0.0001

    /** 傳入單一股票的交易；目前沒有持股時回傳 0 */
    fun holdingDays(transactions: List<TransactionItem>, today: LocalDate): Int {
        val start = currentHoldingStart(transactions) ?: return 0
        return start.daysUntil(today).coerceAtLeast(0)
    }

    private fun currentHoldingStart(transactions: List<TransactionItem>): LocalDate? {
        var shares = 0.0
        var start: LocalDate? = null

        val sorted = transactions.sortedWith(compareBy<TransactionItem> { it.date }.thenBy { it.id })
        for (trade in sorted) {
            val before = shares
            when (trade.type) {
                TransactionType.BUY,
                TransactionType.STOCK_DIVIDEND,
                TransactionType.SPLIT,
                TransactionType.CAPITAL_REDUCTION -> shares += trade.shares // 減資的 shares 為負數
                TransactionType.SELL -> shares -= minOf(shares, trade.shares.toDouble())
                TransactionType.DIVIDEND,
                TransactionType.DEPOSIT,
                TransactionType.WITHDRAW,
                TransactionType.ADJUSTMENT -> {}
            }
            if (shares < EPSILON) {
                shares = 0.0
                start = null
            } else if (before < EPSILON) {
                start = trade.date
            }
        }
        return start
    }
}
