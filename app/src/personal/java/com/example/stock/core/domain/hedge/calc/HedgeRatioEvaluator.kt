package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.HedgeBandStatus
import com.example.stock.core.domain.hedge.model.HedgeRatio
import com.example.stock.core.domain.hedge.model.HedgeRules
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/**
 * 避險比例與區間判斷（避險功能架構 6.3）：避險比例 = 淨空單名目 ÷ 避險基礎。
 *
 * 區間判斷用整數乘法比較（空單 × 10000 與 基礎 × bp），不經過四捨五入，也不用 Double。
 */
object HedgeRatioEvaluator {

    private val BP_SCALE = BigInteger.valueOf(10_000L)

    /** 顯示用比例保留的小數位數；判斷不靠它 */
    private const val RATIO_SCALE = 10

    fun evaluate(netShortNotional: Long, baseValue: Long, rules: HedgeRules): HedgeRatio {
        if (baseValue <= 0L) return HedgeRatio(ratio = null, status = HedgeBandStatus.NO_BASE)
        if (netShortNotional <= 0L) return HedgeRatio(ratio = BigDecimal.ZERO, status = HedgeBandStatus.NO_SHORT)

        val ratio = BigDecimal(netShortNotional).divide(BigDecimal(baseValue), RATIO_SCALE, RoundingMode.HALF_UP)

        val scaledShort = BigInteger.valueOf(netShortNotional).multiply(BP_SCALE)
        val base = BigInteger.valueOf(baseValue)
        val lower = base.multiply(BigInteger.valueOf(rules.lowerBandBp))
        val upper = base.multiply(BigInteger.valueOf(rules.upperBandBp))

        val status = when {
            scaledShort < lower -> HedgeBandStatus.BELOW
            scaledShort > upper -> HedgeBandStatus.ABOVE
            else -> HedgeBandStatus.IN_BAND
        }
        return HedgeRatio(ratio = ratio, status = status)
    }
}
