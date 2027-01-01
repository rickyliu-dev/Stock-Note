package com.example.stock.core.domain.swing.calc

import com.example.stock.core.domain.swing.model.SwingCashFlow
import com.example.stock.core.domain.swing.model.SwingCashFlowType
import com.example.stock.core.domain.swing.model.SwingQuarter

/**
 * 當季新投入資金 C（卡 41）= 當季入金 − 當季出金，
 * 排除標記成分紅提領的出金（提領發生在下一季，L 已經扣過，不能再扣一次）。
 * 換帳戶移進來、移出去的股票照當天市值也算（2026-12-30）：搬以前的賺賠留在原帳戶，之後的才算這個帳戶的。
 * 市值和 G 一樣先扣預估賣出成本（2027-01-01），不然移出的帳戶會多賺、移入的會多賠這筆成本。
 */
object SwingNewCapitalCalculator {

    fun newCapital(flows: List<SwingCashFlow>, withdrawalMarkIds: Set<Long>, quarter: SwingQuarter): Long =
        flows
            .filter { SwingQuarterCalendar.contains(quarter, it.date) && (it.isStockMove || it.transactionId !in withdrawalMarkIds) }
            .sumOf(::signed)

    /** [newCapital] 裡有多少是換帳戶的股票（移入 +、移出 −） */
    fun movedStocks(flows: List<SwingCashFlow>, quarter: SwingQuarter): Long =
        flows.filter { it.isStockMove && SwingQuarterCalendar.contains(quarter, it.date) }.sumOf(::signed)

    private fun signed(flow: SwingCashFlow): Long = when (flow.type) {
        SwingCashFlowType.DEPOSIT -> flow.amount
        SwingCashFlowType.WITHDRAW -> -flow.amount
    }
}
