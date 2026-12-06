package com.example.stock.core.domain.swing.calc

import com.example.stock.core.domain.swing.model.SwingCashFlow
import com.example.stock.core.domain.swing.model.SwingCashFlowType
import com.example.stock.core.domain.swing.model.SwingQuarter

/**
 * 當季新投入資金 C（卡 41）= 當季入金 − 當季出金，
 * 排除標記成分紅提領的出金（提領發生在下一季，L 已經扣過，不能再扣一次）。
 */
object SwingNewCapitalCalculator {

    fun newCapital(flows: List<SwingCashFlow>, withdrawalMarkIds: Set<Long>, quarter: SwingQuarter): Long =
        flows
            .filter { SwingQuarterCalendar.contains(quarter, it.date) && it.transactionId !in withdrawalMarkIds }
            .sumOf { flow ->
                when (flow.type) {
                    SwingCashFlowType.DEPOSIT -> flow.amount
                    SwingCashFlowType.WITHDRAW -> -flow.amount
                }
            }
}
