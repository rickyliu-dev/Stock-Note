package com.example.stock.core.domain.hedge.model

/**
 * 空單取利出金的拆分結果（說明書 v0.11）。
 *
 * @param pct 拆分用的 X（0–100）
 * @param reward 轉進獎勵帳戶的金額（只能花、還沒指定用途，不進待分配池）
 * @param toCash 照原本流程回現貨（現金帳戶入金）的金額
 */
data class ShortProfitRewardSplit(
    val pct: Long,
    val reward: Long,
    val toCash: Long
)
