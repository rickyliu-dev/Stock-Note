package com.example.stock.core.domain.hedge.model

/**
 * 選擇 2（出金買現貨）的試算結果（輔助 B）。金額單位都是元。
 *
 * @param totalAmount 買進合計 = 各檔買進金額合計
 * @param withdrawable 期貨帳戶可出金金額（卡 29 起只用來加註，不再是上限）
 * @param buyable 可買回 = 總池 − T − 還沒花的可花（試算的上限，2026-12-30）
 * @param safeToTake 不壓低維持率最多能拿多少（備用金池同一個數字）
 * @param fromCash 買進合計中先用現金帳戶的部分 = min(合計, 現金合計)
 * @param fromWithdraw 不夠的部分從期貨出金 = 合計 − [fromCash]
 * @param hasMarginRecord 沒有維持率紀錄時上限只算現金帳戶
 * @param addedBase 避險基礎增加的部分 = Σ（買進金額 × 權重），沒勾選計入的標的不算
 */
data class OptionTwoResult(
    val totalAmount: Long,
    val withdrawable: Long,
    val buyable: Long,
    val fromCash: Long,
    val fromWithdraw: Long,
    val hasMarginRecord: Boolean,
    val addedBase: Long,
    val baseBefore: Long,
    val baseAfter: Long,
    val netShortNotional: Long,
    val ratioBefore: HedgeRatio,
    val ratioAfter: HedgeRatio,
    val safeToTake: Long
) {
    /** 買這麼多會壓低維持率；和備用金池的提醒同一個標準 */
    val withdrawExceedsBase: Boolean get() = totalAmount > safeToTake
}
