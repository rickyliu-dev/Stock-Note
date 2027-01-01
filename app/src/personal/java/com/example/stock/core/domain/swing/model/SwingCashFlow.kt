package com.example.stock.core.domain.swing.model

import kotlinx.datetime.LocalDate

/**
 * 波段帳戶的一筆入金或出金（卡 41），由核心的交易轉換而來；amount 一律是正數，單位新台幣元。
 *
 * @param isStockMove 不是現金，是那天把股票移進來或移出去（2026-12-30），amount 是當天市值扣掉預估賣出成本（2027-01-01，
 *   和庫存價值 G 一致；市值比最低手續費還小時會是負的）；
 *   一樣算進當季新投入資金 C，但不能拿來當分紅提領或償還，這時 [transactionId] 沒有意義
 */
data class SwingCashFlow(
    val transactionId: Long,
    val date: LocalDate,
    val type: SwingCashFlowType,
    val amount: Long,
    val isStockMove: Boolean = false
)
