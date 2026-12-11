package com.example.stock.feature.hedge.transfers

import com.example.stock.core.domain.hedge.model.FuturesCashTransferRow
import com.example.stock.core.domain.hedge.model.HedgeCashAccountRow

/**
 * 期貨出入金頁的狀態（卡 56）；rows 為 null 代表還在讀取。
 *
 * @param accounts 可以選的現金帳戶（勾選、開現金管理、新台幣）
 */
data class FuturesCashTransfersUiState(
    val rows: List<FuturesCashTransferRow>? = null,
    val accounts: List<HedgeCashAccountRow> = emptyList()
)
