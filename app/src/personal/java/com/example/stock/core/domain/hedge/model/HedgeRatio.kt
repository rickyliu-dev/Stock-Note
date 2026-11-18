package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal

/**
 * 避險比例的計算結果。
 *
 * @param ratio 淨空單名目 ÷ 避險基礎（0.19158 代表 19.158%）；避險基礎為 0 時是 null。
 *              只用來顯示，區間判斷不靠這個值（見 HedgeRatioEvaluator）。
 */
data class HedgeRatio(
    val ratio: BigDecimal?,
    val status: HedgeBandStatus
)
