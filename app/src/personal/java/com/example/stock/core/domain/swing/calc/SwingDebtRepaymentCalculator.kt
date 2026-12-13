package com.example.stock.core.domain.swing.calc

import com.example.stock.core.domain.swing.model.SwingDebtRepayment
import com.example.stock.core.domain.swing.model.SwingQuarter

/** 償還欠帳的小計算（雜項 28） */
object SwingDebtRepaymentCalculator {

    /** 日期落在 [quarter] 的償還總額：要從這一季結算的前季欠帳 E 扣掉 */
    fun repaidIn(repayments: List<SwingDebtRepayment>, quarter: SwingQuarter): Long =
        repayments.filter { SwingQuarterCalendar.contains(quarter, it.date) }.sumOf { it.amount }

    /** 這一季結算要用的 E：上一季剩餘欠帳 − 本季償還；還超過時是負數，代表之後的分紅會先扣回來 */
    fun carriedDebt(previousRemainingDebt: Long, repayments: List<SwingDebtRepayment>, quarter: SwingQuarter): Long =
        previousRemainingDebt - repaidIn(repayments, quarter)

    /** 不算進當季新投入資金 C 的核心交易 id */
    fun transactionIds(repayments: List<SwingDebtRepayment>): Set<Long> =
        repayments.mapNotNull { it.transactionId }.toSet()
}
