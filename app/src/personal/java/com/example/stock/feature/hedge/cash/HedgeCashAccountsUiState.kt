package com.example.stock.feature.hedge.cash

import com.example.stock.core.domain.hedge.model.HedgeCashAccountRow

/**
 * 現金帳戶頁的狀態（卡 29）；rows 為 null 代表還在讀取。
 *
 * @param cashTotal 勾選帳戶的現金合計（元）
 */
data class HedgeCashAccountsUiState(
    val rows: List<HedgeCashAccountRow>? = null,
    val cashTotal: Long = 0L
)
