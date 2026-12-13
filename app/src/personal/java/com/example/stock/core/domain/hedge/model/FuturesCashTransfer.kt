package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 一筆期貨出入金紀錄（卡 56，架構 5.11），和核心現金帳戶的入金／出金成對記錄。
 *
 * @param amount 金額（元），> 0
 * @param cashAccountId 另一邊的核心帳戶；不建外鍵，核心刪帳戶時紀錄保留
 * @param coreTransactionId 核心那筆交易的 id；核心那筆被刪掉時保留原值，由畫面判斷「已不存在」。
 *   空單取利出金全部進獎勵帳戶（X = 100）時沒有核心那筆，是 null
 * @param rewardAmount 空單取利出金轉進獎勵帳戶的金額（說明書 v0.11）；一般出金、入金是 0
 */
data class FuturesCashTransfer(
    val id: Long = 0L,
    val date: LocalDate,
    val direction: FuturesCashTransferDirection,
    val amount: Long,
    val cashAccountId: Long,
    val coreTransactionId: Long?,
    val note: String = "",
    val rewardAmount: Long = 0L
) {
    /** 是不是空單取利出金（有拆出獎勵） */
    val isShortProfit: Boolean get() = rewardAmount > 0L

    /** 核心現金帳戶那筆的金額：出金扣掉獎勵的部分 */
    val cashAmount: Long get() = amount - rewardAmount
}
