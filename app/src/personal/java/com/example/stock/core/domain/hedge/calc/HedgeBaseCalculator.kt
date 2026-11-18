package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.HedgeSymbolConfig
import com.example.stock.core.domain.hedge.model.SpotHolding
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 避險基礎（加權現貨市值，避險功能架構 6.1）：
 * Σ（股數 × 現價 × weightTimes100 ÷ 100），只加總 includeInExposure = true 的「帳戶＋代號」。
 */
object HedgeBaseCalculator {

    private val HUNDRED = BigDecimal(100)

    /** 單一持股的加權市值（未四捨五入） */
    fun weightedValue(holding: SpotHolding, weightTimes100: Long): BigDecimal =
        holding.shares
            .multiply(holding.price)
            .multiply(BigDecimal(weightTimes100))
            .divide(HUNDRED)

    /**
     * 每一檔先算出加權市值，全部加總後才四捨五入到元。
     * 沒設定過的標的（configs 裡沒有那一列）視為不計入。
     * 非新台幣帳戶的持股一律不計入（沒有匯率，不能把 USD 當成新台幣加總）。
     */
    fun calculate(holdings: List<SpotHolding>, configs: List<HedgeSymbolConfig>): Long {
        val included = configs
            .filter { it.includeInExposure }
            .associateBy { it.accountId to it.symbol }

        var total = BigDecimal.ZERO
        for (holding in holdings) {
            if (!holding.isHedgeCurrency) continue
            val config = included[holding.accountId to holding.symbol] ?: continue
            total = total.add(weightedValue(holding, config.weightTimes100))
        }
        return total.setScale(0, RoundingMode.HALF_UP).toLong()
    }
}
