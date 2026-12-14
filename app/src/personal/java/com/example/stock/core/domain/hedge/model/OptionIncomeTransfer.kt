package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 一筆收租資金的取利實收／提領／回補紀錄（卡 57，hedge.db 的 option_income_transfer）。
 * 只記錄，不寫核心帳戶；實際轉錢照舊在記帳 App 做（任務卡待確認 1：照說明書第八節，收租不走 X% 獎勵）。
 *
 * @param amount 元，> 0
 */
data class OptionIncomeTransfer(
    val id: Long = 0L,
    val date: LocalDate,
    val kind: OptionIncomeTransferKind,
    val amount: Long,
    val note: String = ""
)
