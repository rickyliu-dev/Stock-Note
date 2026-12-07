package com.example.stock.feature.home.component

import kotlin.math.roundToInt

/**
 * 折線圖的觸控位置 → 第幾個點（雜項 17）。點平均分布在寬度上：第 i 個點的 x ＝ i × 寬度 ÷ (點數 − 1)。
 */
object ChartPointLocator {

    /** 最接近 [x] 的點；超出左右邊界時取第一個或最後一個；沒有點時 null */
    fun nearestIndex(x: Float, width: Float, count: Int): Int? {
        if (count <= 0) return null
        if (count == 1 || width <= 0f) return 0
        val step = width / (count - 1)
        return (x / step).roundToInt().coerceIn(0, count - 1)
    }
}
