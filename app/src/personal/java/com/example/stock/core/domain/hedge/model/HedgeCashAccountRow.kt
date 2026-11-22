package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal

/**
 * 現金帳戶頁的一列（卡 29，架構 5.10）。
 *
 * @param cashBalance 核心算出的現金餘額（帳戶幣別）；沒開現金管理時 null
 * @param included 有沒有勾選參與避險；不能勾的帳戶一律 false
 * @param disabledReason 不能勾的原因（非新台幣、沒開現金管理）；可以勾時 null
 */
data class HedgeCashAccountRow(
    val accountId: Long,
    val name: String,
    val currency: String,
    val cashBalance: BigDecimal?,
    val included: Boolean,
    val disabledReason: String?
) {
    val isSelectable: Boolean get() = disabledReason == null
}
