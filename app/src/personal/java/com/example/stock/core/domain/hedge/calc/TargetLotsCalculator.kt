package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.TargetLots
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 建議口數（避險功能架構 6.4）：讓「口數 × 每口名目 ÷ 避險基礎」最接近目標比例的整數口數（不小於 0），
 * 兩個口數一樣接近時取口數少的。
 */
object TargetLotsCalculator {

    private const val RATIO_SCALE = 10

    /**
     * @param notionalPerLot 每口名目（元）= 現價 × 契約乘數
     * @return 避險基礎或每口名目不是正數時無法計算，回傳 null
     */
    fun calculate(
        baseValue: Long,
        notionalPerLot: BigDecimal,
        currentLots: Long,
        targetBp: Long
    ): TargetLots? {
        if (baseValue <= 0L || notionalPerLot.signum() <= 0 || targetBp < 0L) return null

        // 目標名目 = 避險基礎 × 目標比例；除以 10000 用移動小數點，不會有誤差
        val targetNotional = BigDecimal(baseValue).multiply(BigDecimal(targetBp)).movePointLeft(4)

        val lowerLots = targetNotional.divideToIntegralValue(notionalPerLot)
        val upperLots = lowerLots.add(BigDecimal.ONE)
        val lowerGap = targetNotional.subtract(lowerLots.multiply(notionalPerLot))
        val upperGap = upperLots.multiply(notionalPerLot).subtract(targetNotional)

        // 一樣接近（lowerGap == upperGap）時取口數少的
        val chosen = if (lowerGap <= upperGap) lowerLots else upperLots
        val targetLots = chosen.toLong()

        val ratioAfter = chosen.multiply(notionalPerLot)
            .divide(BigDecimal(baseValue), RATIO_SCALE, RoundingMode.HALF_UP)

        return TargetLots(
            targetLots = targetLots,
            lotsDiff = targetLots - currentLots,
            ratioAfter = ratioAfter
        )
    }
}
