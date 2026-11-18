package com.example.stock.core.domain.hedge.model

/**
 * 計算名目用的一筆未平倉部位：方向、口數、採用的現價與契約乘數。
 * 單筆名目 = 現價 × 乘數 × 口數。
 */
data class FuturesExposure(
    val side: FuturesSide,
    val lots: Long,
    val priceTimes100: Long,
    val multiplier: Long
)
