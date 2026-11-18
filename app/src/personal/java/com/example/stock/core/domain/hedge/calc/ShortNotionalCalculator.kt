package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesExposure
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.ShortNotional
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 空單名目（避險功能架構 6.2）：
 * 單筆名目 = 現價 × 契約乘數 × 口數；淨空單名目 = Σ 空單 − Σ 多單，小於 0 時當作 0。
 */
object ShortNotionalCalculator {

    /** 單筆名目（元，未四捨五入） */
    fun notional(priceTimes100: Long, multiplier: Long, lots: Long): BigDecimal =
        BigDecimal(priceTimes100)
            .multiply(BigDecimal(multiplier))
            .multiply(BigDecimal(lots))
            .movePointLeft(2)

    fun calculate(exposures: List<FuturesExposure>): ShortNotional {
        var short = BigDecimal.ZERO
        var long = BigDecimal.ZERO
        for (exposure in exposures) {
            val value = notional(exposure.priceTimes100, exposure.multiplier, exposure.lots)
            when (exposure.side) {
                FuturesSide.SHORT -> short = short.add(value)
                FuturesSide.LONG -> long = long.add(value)
            }
        }
        val grossShort = short.setScale(0, RoundingMode.HALF_UP).toLong()
        val grossLong = long.setScale(0, RoundingMode.HALF_UP).toLong()
        return ShortNotional(
            grossShort = grossShort,
            grossLong = grossLong,
            net = maxOf(0L, grossShort - grossLong)
        )
    }
}
