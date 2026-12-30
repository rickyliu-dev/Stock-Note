package com.example.stock.core.domain.swing.model

/** 核心的某筆出金是哪一季的分紅提領（卡 41） */
data class SwingWithdrawalMark(
    val transactionId: Long,
    /** 哪個帳戶的結算 */
    val accountId: Long,
    val quarter: SwingQuarter
)
