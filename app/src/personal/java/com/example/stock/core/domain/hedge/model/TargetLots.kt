package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal

/**
 * 建議口數的計算結果（避險功能架構 6.4）。
 *
 * @param targetLots 最接近目標比例的整數口數
 * @param lotsDiff 與目前口數的差（正數 = 加空，負數 = 減空）
 * @param ratioAfter 調整後的比例（0.2874 代表 28.74%）
 */
data class TargetLots(
    val targetLots: Long,
    val lotsDiff: Long,
    val ratioAfter: BigDecimal
)
