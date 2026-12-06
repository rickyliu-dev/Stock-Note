package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.TargetLots
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 建議口數（避險功能架構 6.4，雜項 20 改用名目算）：
 * 讓「其他淨名目 ＋ 口數 × 每口名目」最接近目標名目（避險基礎 × 目標比例）的整數口數（不小於 0），
 * 兩個口數一樣接近時取口數少的。
 *
 * 其他淨名目 = 參考契約那幾口以外的部位貢獻的名目（見 [HedgeLotsCalculator.otherNetNotional]），
 * 例如別的契約的鎖利多單會讓它變成負數；沒有其他部位時是 0，結果和只看口數相同。
 */
object TargetLotsCalculator {

    private const val RATIO_SCALE = 10

    /**
     * @param notionalPerLot 每口名目（元）= 現價 × 契約乘數
     * @param currentLots 參考契約目前的口數（同契約空單 − 多單）
     * @param otherNetNotional 其他淨名目（元），可以是負數
     * @return 避險基礎或每口名目不是正數時無法計算，回傳 null
     */
    fun calculate(
        baseValue: Long,
        notionalPerLot: BigDecimal,
        currentLots: Long,
        targetBp: Long,
        otherNetNotional: BigDecimal = BigDecimal.ZERO
    ): TargetLots? {
        if (baseValue <= 0L || notionalPerLot.signum() <= 0 || targetBp < 0L) return null

        // 目標名目 = 避險基礎 × 目標比例；除以 10000 用移動小數點，不會有誤差
        val targetNotional = BigDecimal(baseValue).multiply(BigDecimal(targetBp)).movePointLeft(4)
        // 參考契約要補上的名目；其他部位已經超過目標時是負數，口數只能是 0
        val neededNotional = targetNotional.subtract(otherNetNotional)

        val chosen = if (neededNotional.signum() <= 0) {
            BigDecimal.ZERO
        } else {
            val lowerLots = neededNotional.divideToIntegralValue(notionalPerLot)
            val upperLots = lowerLots.add(BigDecimal.ONE)
            val lowerGap = neededNotional.subtract(lowerLots.multiply(notionalPerLot))
            val upperGap = upperLots.multiply(notionalPerLot).subtract(neededNotional)
            // 一樣接近（lowerGap == upperGap）時取口數少的
            if (lowerGap <= upperGap) lowerLots else upperLots
        }
        val targetLots = chosen.toLong()

        val notionalAfter = otherNetNotional.add(chosen.multiply(notionalPerLot)).max(BigDecimal.ZERO)
        val ratioAfter = notionalAfter.divide(BigDecimal(baseValue), RATIO_SCALE, RoundingMode.HALF_UP)

        return TargetLots(
            targetLots = targetLots,
            lotsDiff = targetLots - currentLots,
            ratioAfter = ratioAfter
        )
    }
}
