package com.example.stock.core.domain.swing.calc

import java.math.BigDecimal
import java.math.RoundingMode

/** 0050 當季報酬率（卡 41），當作波段帳戶的比較基準 */
object SwingBenchmarkCalculator {

    /**
     * 季末 ÷ 季初 − 1，單位 bp（四捨五入），例如 109.35 → 112.40 為 279（2.79%）。
     * 價格是 ×100 的整數；任一個沒有資料或季初價格不是正數時回傳 null。
     */
    fun returnBp(startPriceTimes100: Long?, endPriceTimes100: Long?): Long? {
        if (startPriceTimes100 == null || endPriceTimes100 == null || startPriceTimes100 <= 0L) return null
        return BigDecimal(endPriceTimes100 - startPriceTimes100)
            .multiply(BigDecimal(10_000))
            .divide(BigDecimal(startPriceTimes100), 0, RoundingMode.HALF_UP)
            .toLong()
    }
}
