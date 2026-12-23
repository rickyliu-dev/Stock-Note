package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 一筆期貨出入金紀錄（卡 56，架構 5.11），和核心現金帳戶的入金／出金成對記錄。
 *
 * @param amount 金額（元），> 0
 * @param cashAccountId 另一邊的核心帳戶；不建外鍵，核心刪帳戶時紀錄保留。
 *   [NO_CASH_ACCOUNT] 代表只記期貨出金、不記進任何現金帳戶（收租可花／撥捐款連動的出金，2026-12-16）
 * @param coreTransactionId 核心那筆交易的 id；核心那筆被刪掉時保留原值，由畫面判斷「已不存在」。
 *   空單取利出金全部進獎勵帳戶（X = 100）時沒有核心那筆，是 null
 * @param rewardAmount 空單取利出金轉進獎勵帳戶的金額（說明書 v0.11）；一般出金、入金是 0
 * @param rewardPct 記錄當時的 X（v36，2026-12-23：規則改 X 不溯及既往），之後修改這筆還是用它拆分；不是空單取利時是 null
 */
data class FuturesCashTransfer(
    val id: Long = 0L,
    val date: LocalDate,
    val direction: FuturesCashTransferDirection,
    val amount: Long,
    val cashAccountId: Long,
    val coreTransactionId: Long?,
    val note: String = "",
    val rewardAmount: Long = 0L,
    val rewardPct: Long? = null
) {
    /** 是不是空單取利出金（有拆出獎勵） */
    val isShortProfit: Boolean get() = rewardAmount > 0L

    /** 有沒有另一邊的現金帳戶；只記期貨出金的那種沒有 */
    val hasCashLeg: Boolean get() = cashAccountId != NO_CASH_ACCOUNT

    /** 核心現金帳戶那筆的金額：出金扣掉獎勵的部分；只記期貨出金的是 0 */
    val cashAmount: Long get() = if (hasCashLeg) amount - rewardAmount else 0L

    companion object {
        /**
         * 只記期貨出金、不記進現金帳戶（2026-12-16 Ricky：收租可花／撥捐款的錢他自己從期貨提領，
         * 在自己的記帳軟體裡轉帳）。核心帳戶 id 從 1 開始，所以用 0 當「沒有」，不用改資料庫。
         */
        const val NO_CASH_ACCOUNT = 0L
    }
}
