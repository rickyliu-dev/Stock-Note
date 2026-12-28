package com.example.stock.feature.hedge.transfers

import com.example.stock.core.domain.hedge.model.FuturesCashTransferRow
import com.example.stock.core.domain.hedge.model.HedgeCashAccountRow
import com.example.stock.core.domain.hedge.model.HedgeRules

/**
 * 期貨出入金頁的狀態（卡 56）；rows 為 null 代表還在讀取。
 *
 * @param accounts 可以選的現金帳戶（勾選、開現金管理、新台幣）
 * @param rewardPct 空單取利出金分給獎勵帳戶的百分比 X（說明書 v0.11）
 * @param rewardBalance 獎勵帳戶餘額
 * @param grouped 清單：true = 一頁一年照月份彙總，false = 一頁一個月、一筆一列（2026-12-28）
 */
data class FuturesCashTransfersUiState(
    val rows: List<FuturesCashTransferRow>? = null,
    val accounts: List<HedgeCashAccountRow> = emptyList(),
    val rewardPct: Long = HedgeRules.DEFAULT.shortProfitRewardPct,
    val rewardBalance: Long = 0L,
    val grouped: Boolean = false
)
