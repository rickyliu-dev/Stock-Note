package com.example.stock.core.domain.swing.model

import kotlinx.datetime.LocalDate

/** 波段帳戶的一筆入金或出金（卡 41），由核心的交易轉換而來；amount 一律是正數，單位新台幣元 */
data class SwingCashFlow(
    val transactionId: Long,
    val date: LocalDate,
    val type: SwingCashFlowType,
    val amount: Long
)
