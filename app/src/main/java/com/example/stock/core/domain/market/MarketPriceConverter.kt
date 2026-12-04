package com.example.stock.core.domain.market

import java.math.BigDecimal
import java.math.RoundingMode

/** 從 BigDecimal 轉成程式其他地方使用的價格型別 */
object MarketPriceConverter {

    /** 給核心既有程式用 */
    fun toDouble(value: BigDecimal): Double = value.toDouble()

    /** 92.4 → 9240；四捨五入（HALF_UP），直接從 BigDecimal 換算，不經過 Double */
    fun toTimes100(value: BigDecimal): Long =
        value.movePointRight(2).setScale(0, RoundingMode.HALF_UP).longValueExact()
}
