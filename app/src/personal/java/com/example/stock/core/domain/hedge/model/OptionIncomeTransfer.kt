package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 一筆收租錢的去處紀錄（卡 57，hedge.db 的 option_income_transfer）：可花、買回現貨或捐款（從可花出）。
 * 可花和捐款只記錄，不寫核心帳戶。可花不走空單取利的 X% 獎勵（說明書第八節）。
 * 買回現貨（2026-12-14 起）和核心的現貨買進成對記錄，只要記一次：[coreTransactionId] 是核心那筆買進。
 *
 * @param amount 元，> 0；買回是成交金額 ＋ 手續費，和核心那筆買進的總額相同
 * @param coreTransactionId 核心那筆買進的 id；可花、捐款是 null。核心那筆被刪掉時保留原值，由畫面判斷「已不存在」
 * @param futuresTransferId 連動的期貨出金紀錄 id（2026-12-16 起，可花／撥捐款可以勾「同時記期貨出金」）；
 *   兩筆連動：刪一筆另一筆一起刪，改期貨出金的日期、金額時這筆跟著改。沒連動是 null
 */
data class OptionIncomeTransfer(
    val id: Long = 0L,
    val date: LocalDate,
    val kind: OptionIncomeTransferKind,
    val amount: Long,
    val note: String = "",
    val coreTransactionId: Long? = null,
    val futuresTransferId: Long? = null
)
