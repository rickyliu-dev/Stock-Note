package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.SpotHolding
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 加空單所需資金與賣出上限（輔助 A，避險功能架構 6.8）。純計算，金額用整數與 BigDecimal，不用 Double。
 * 卡 29 起，保留水位與完整試算由 [ReservePoolCalculator] 取代，這裡只留它共用的幾個公式。
 */
object HedgeFundingCalculator {

    private val HUNDRED = BigDecimal(100)
    private val BP_SCALE = BigDecimal(10_000)

    /** 加空單所需資金 = 口數 × 每口原始保證金 × 維持率基準 ÷ 100（預設 300% → 3 倍） */
    fun requiredFunding(lots: Long, marginPerLot: Long, maintenanceBasePct: Long): Long =
        BigDecimal(lots)
            .multiply(BigDecimal(marginPerLot))
            .multiply(BigDecimal(maintenanceBasePct))
            .divide(HUNDRED, 0, RoundingMode.HALF_UP)
            .toLong()

    /** 可賣出標的的持股市值：所有新台幣帳戶合計，不乘權重；先加總再四捨五入到元 */
    fun sellSymbolMarketValue(holdings: List<SpotHolding>, sellSymbol: String): Long {
        var total = BigDecimal.ZERO
        for (holding in holdings) {
            if (!holding.isHedgeCurrency) continue
            if (!holding.symbol.equals(sellSymbol.trim(), ignoreCase = true)) continue
            total = total.add(holding.shares.multiply(holding.price))
        }
        return total.setScale(0, RoundingMode.HALF_UP).toLong()
    }

    /** 可賣出的上限 = 持股市值 × 賣出上限比例 */
    fun sellCap(marketValue: Long, sellCapBp: Long): Long =
        BigDecimal(marketValue)
            .multiply(BigDecimal(sellCapBp))
            .divide(BP_SCALE, 0, RoundingMode.HALF_UP)
            .toLong()
}
