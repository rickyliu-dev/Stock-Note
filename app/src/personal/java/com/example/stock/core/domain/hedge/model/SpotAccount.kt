package com.example.stock.core.domain.hedge.model

/**
 * 核心的帳戶，避險這邊只需要 id、名稱、幣別與是否開現金管理。
 *
 * @param cashManagementEnabled 核心 Account.isCashManagementEnabled；有開才算得出現金、才能當避險的現金帳戶（卡 29）
 */
data class SpotAccount(
    val id: Long,
    val name: String,
    val currency: String = SpotHolding.HEDGE_CURRENCY,
    val cashManagementEnabled: Boolean = false
) {
    /** 新台幣帳戶的持股才能計入避險基礎 */
    val isHedgeCurrency: Boolean get() = SpotHolding.isHedgeCurrency(currency)
}
