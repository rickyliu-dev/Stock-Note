package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionEntry
import com.example.stock.core.domain.hedge.model.OptionOpenCost
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 收租開倉的手續費和期交稅（2026-12-30）。
 *
 * ```
 * 手續費       = 每口手續費 × 2 腳 × 組數
 * 每腳期交稅   = 每口（點數 × 每點金額 × 0.1%，四捨五入到元）× 組數
 * ```
 * 只算開倉這一次：最大獲利的前提是放到結算、兩腳都歸零，歸零就沒有平倉的成交。
 * 選擇權期交稅率照期交所費用表是權利金的 0.001。
 */
object OptionOpenCostCalculator {

    /** 期交稅率的小數位移：0.1% = 移 3 位 */
    private const val TAX_RATE_SHIFT = 3
    private const val LEGS = 2L

    fun of(entry: OptionEntry, sets: Long, pointValue: Long): OptionOpenCost = OptionOpenCost(
        fee = entry.feePerLot * LEGS * sets,
        sellTax = taxPerLot(entry.sellPremiumTimes100, pointValue) * sets,
        buyTax = taxPerLot(entry.buyPremiumTimes100, pointValue) * sets
    )

    private fun taxPerLot(premiumTimes100: Long, pointValue: Long): Long =
        BigDecimal.valueOf(premiumTimes100)
            .movePointLeft(2)
            .multiply(BigDecimal.valueOf(pointValue))
            .movePointLeft(TAX_RATE_SHIFT)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
}
