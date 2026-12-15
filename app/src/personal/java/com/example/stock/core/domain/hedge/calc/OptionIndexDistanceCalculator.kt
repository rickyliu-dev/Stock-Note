package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionIndexDistance
import com.example.stock.core.domain.hedge.model.OptionIndexZone
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 加權指數離收租價差兩腳的距離（避險頁改版，2026-12-15）。
 * 最大獲利與最大虧損都已鎖定，剩下只看指數走到哪：碰到 SC 取利，碰到 BC 考慮提前平倉。
 */
object OptionIndexDistanceCalculator {

    fun of(spread: OptionSpread, index: BigDecimal): OptionIndexDistance {
        val sell = BigDecimal(spread.sellStrike)
        val buy = BigDecimal(spread.buyStrike)
        val (toSell, toBuy) = when (spread.type) {
            // Bear Call：指數往上走才危險
            OptionSpreadType.CALL -> sell - index to buy - index
            // Bull Put：指數往下走才危險
            OptionSpreadType.PUT -> index - sell to index - buy
        }
        val zone = when {
            toBuy.signum() <= 0 -> OptionIndexZone.BUY_TOUCHED
            toSell.signum() <= 0 -> OptionIndexZone.SELL_TOUCHED
            else -> OptionIndexZone.SAFE
        }
        return OptionIndexDistance(toSell.points(), toBuy.points(), zone)
    }

    /**
     * 最需要注意的一組：先看碰到的程度（碰到 BC ＞ 碰到 SC ＞ 安全），同一級再看離賣方最近的。
     * 沒有指數或沒有未平倉時是 null。
     */
    fun nearest(spreads: List<OptionSpread>, index: BigDecimal?): Pair<OptionSpread, OptionIndexDistance>? {
        if (index == null) return null
        return spreads
            .map { it to of(it, index) }
            .minWithOrNull(compareByDescending<Pair<OptionSpread, OptionIndexDistance>> { it.second.zone.ordinal }.thenBy { it.second.toSell })
    }

    private fun BigDecimal.points(): Long = setScale(0, RoundingMode.HALF_UP).toLong()
}
