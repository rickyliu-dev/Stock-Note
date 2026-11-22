package com.example.stock.feature.hedge.simulation

/**
 * 選擇 2 試算畫面上的一列輸入：要買哪個「帳戶＋代號」、買多少錢（文字，算的時候才轉換）。
 *
 * @param key 畫面用的固定鍵（刪除、重排時不會亂）
 * @param accountId／[symbol] 還沒選標的時為 null
 */
data class PurchaseInput(
    val key: Int,
    val accountId: Long? = null,
    val symbol: String? = null,
    val amountText: String = ""
)
