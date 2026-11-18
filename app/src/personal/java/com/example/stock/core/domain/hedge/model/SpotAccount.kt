package com.example.stock.core.domain.hedge.model

/** 核心的帳戶，避險這邊只需要 id、名稱與幣別 */
data class SpotAccount(
    val id: Long,
    val name: String,
    val currency: String = SpotHolding.HEDGE_CURRENCY
) {
    /** 新台幣帳戶的持股才能計入避險基礎 */
    val isHedgeCurrency: Boolean get() = SpotHolding.isHedgeCurrency(currency)
}
