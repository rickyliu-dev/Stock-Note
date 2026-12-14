package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 一筆收租可用資金的去處紀錄（卡 57，hedge.db 的 option_income_transfer）：可花、買回現貨或捐款（從可花出）。
 * 只記錄，不寫核心帳戶；實際轉錢照舊在記帳 App 做。可花不走空單取利的 X% 獎勵（說明書第八節）。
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
