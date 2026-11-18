package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal

/**
 * 避險標的設定頁的一列：某帳戶的某檔標的，加上它的設定。
 *
 * @param isConfigured hedge.db 裡有沒有這一列設定；沒設定過的標的顯示為「不勾選、權重 1」，使用者動到才寫入
 * @param hasHolding 目前有沒有持股；false 代表「有設定但已無持股」
 * @param weightedValue 加權市值 = 股數 × 現價 × 權重，不論有沒有勾選都算出來給畫面顯示；單位是 [currency]
 * @param currency 帳戶幣別
 * @param isHedgeCurrency 新台幣帳戶才能勾選；false 時畫面停用勾選框並說明原因
 */
data class HedgeSymbolRow(
    val accountId: Long,
    val symbol: String,
    val name: String,
    val shares: BigDecimal,
    val price: BigDecimal,
    val includeInExposure: Boolean,
    val weightTimes100: Long,
    val weightedValue: Long,
    val isConfigured: Boolean,
    val hasHolding: Boolean,
    val currency: String = SpotHolding.HEDGE_CURRENCY,
    val isHedgeCurrency: Boolean = true
)
