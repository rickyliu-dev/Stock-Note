package com.example.stock.core.domain.hedge.model

/**
 * 選擇 2（出金買現貨）試算的一列：在某帳戶買某檔標的多少錢（輔助 B）。
 *
 * @param amount 買進金額（元），要大於 0
 * @param weightTimes100 該「帳戶＋代號」在避險標的頁的權重
 * @param countsTowardBase 該標的有沒有勾選計入避險；沒勾選的買了也不會增加避險基礎
 */
data class SpotPurchase(
    val accountId: Long,
    val symbol: String,
    val amount: Long,
    val weightTimes100: Long,
    val countsTowardBase: Boolean
)
