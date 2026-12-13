package com.example.stock.core.domain.swing.model

/**
 * 總覽頁「償還欠帳」區塊（雜項 28）。
 *
 * @param lastQuarter 最後一個已結算的季
 * @param remainingDebt 那一季結算後的剩餘欠帳 N
 * @param pendingRepayments 還沒算進任何結算的償還（日期在 [lastQuarter] 之後），由舊到新
 * @param settledRepayments 已經算進某一季結算的償還，由新到舊（只顯示、不能刪）
 * @param linkableWithdrawals 可以改記成償還的核心出金：日期在 [lastQuarter] 之後，還沒標記成分紅提領或償還
 */
data class SwingDebtStatus(
    val lastQuarter: SwingQuarter,
    val remainingDebt: Long,
    val pendingRepayments: List<SwingDebtRepayment>,
    val settledRepayments: List<SwingDebtRepayment>,
    val linkableWithdrawals: List<SwingCashFlow>
) {
    /** 下一次結算會用的欠帳：N − 還沒結算的償還（只有一季待結算時就是下一季的 E） */
    val outstandingDebt: Long get() = remainingDebt - pendingRepayments.sumOf { it.amount }
}
