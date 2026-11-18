package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal

/**
 * 計算避險基礎用的現貨持股：某帳戶的某檔標的。
 *
 * @param price 現價；核心沒有報價時是平均成本（核心既有行為，照用）
 * @param currency 所屬帳戶的幣別（核心 Account.currency）。價格就是這個幣別的金額
 */
data class SpotHolding(
    val accountId: Long,
    val symbol: String,
    val name: String = "",
    val shares: BigDecimal,
    val price: BigDecimal,
    val currency: String = HEDGE_CURRENCY
) {
    /**
     * 能不能計入避險基礎。避險基礎以新台幣計，核心沒有匯率資料，
     * 所以非新台幣帳戶（例如美股 USD 帳戶）一律不計入，也不能勾選（2026-11-17 決定，方案 A）。
     */
    val isHedgeCurrency: Boolean get() = isHedgeCurrency(currency)

    companion object {
        const val HEDGE_CURRENCY = "TWD"

        /** 核心的幣別是自由輸入的文字，比對時忽略大小寫與前後空白 */
        fun isHedgeCurrency(currency: String): Boolean =
            currency.trim().equals(HEDGE_CURRENCY, ignoreCase = true)
    }
}
