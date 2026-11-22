package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.AddShortFunding
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.ReservePool
import com.example.stock.core.domain.hedge.model.SpotHolding
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 備用金池（架構 6.9，卡 29；說明書 v0.6 第六節）。純計算，金額用整數與 BigDecimal，不用 Double。
 * 所有比例、倍數都從 [HedgeRules] 讀。取代輔助 A 的 [HedgeFundingCalculator]（保留水位 = 名目 × 10%）。
 */
object ReservePoolCalculator {

    private val HUNDRED = BigDecimal(100)

    /** T = 原始保證金合計 × 倍數 ÷ 100（倍數存 ×100），四捨五入到元 */
    fun reserveTarget(originalMarginTotal: Long, reserveMultipleTimes100: Long): Long =
        BigDecimal(originalMarginTotal)
            .multiply(BigDecimal(reserveMultipleTimes100))
            .divide(HUNDRED, 0, RoundingMode.HALF_UP)
            .toLong()

    /**
     * @param cashTotal 參與避險的現金帳戶現金合計
     * @param latestMargin 最新一筆維持率紀錄；沒有時 null（權益、原始保證金當 0）
     * @param netShortNotional 淨空單名目（算距下限的漲幅）
     * @param hasCashAccount 有沒有勾選任何現金帳戶
     * @param suggestedAddLots 建議要加的口數；不用加空時 0
     * @param marginPerLot 加空契約的每口原始保證金
     */
    fun calculate(
        cashTotal: Long,
        latestMargin: MarginRecord?,
        netShortNotional: Long,
        holdings: List<SpotHolding>,
        rules: HedgeRules,
        hasCashAccount: Boolean,
        suggestedAddLots: Long = 0L,
        marginPerLot: Long = 0L
    ): ReservePool {
        val equity = latestMargin?.equity ?: 0L
        val originalMargin = latestMargin?.originalMarginTotal ?: 0L
        val withdrawable = if (latestMargin == null) 0L else
            MaintenanceEvaluator.evaluate(equity, originalMargin, rules).withdrawable

        val pool = equity + cashTotal
        val target = reserveTarget(originalMargin, rules.reserveMultipleTimes100)
        val difference = pool - target
        val buyFromCash = if (difference > 0L) minOf(difference, maxOf(0L, cashTotal)) else 0L
        val buyFromWithdraw = if (difference > 0L) difference - buyFromCash else 0L
        val gap = if (difference < 0L) -difference else 0L

        val sellCap = HedgeFundingCalculator.sellCap(
            HedgeFundingCalculator.sellSymbolMarketValue(holdings, rules.sellSymbol),
            rules.sellCapBp
        )
        val baseAmount = percentOf(originalMargin, rules.maintenanceBasePct)
        val topUp = if (latestMargin != null && originalMargin > 0L && equity < baseAmount) baseAmount - equity else 0L

        return ReservePool(
            cashTotal = cashTotal,
            equity = equity,
            originalMarginTotal = originalMargin,
            withdrawable = withdrawable,
            pool = pool,
            reserveTarget = target,
            difference = difference,
            buyFromCash = buyFromCash,
            buyFromWithdraw = buyFromWithdraw,
            gap = gap,
            sellReference = minOf(sellCap, gap),
            topUpToBase = topUp,
            topUpCashShort = maxOf(0L, topUp - maxOf(0L, cashTotal)),
            distanceToFloor = distanceToFloor(latestMargin, netShortNotional, rules),
            hasMarginRecord = latestMargin != null,
            hasCashAccount = hasCashAccount,
            addShort = if (suggestedAddLots > 0L) {
                addShort(suggestedAddLots, marginPerLot, cashTotal + withdrawable, sellCap, originalMargin, rules)
            } else null
        )
    }

    /** 距下限的漲幅（估）=（權益 − 原始保證金 × 下限%）÷ 淨空單名目；比例，例如 0.1138 = 11.38% */
    private fun distanceToFloor(latestMargin: MarginRecord?, netShortNotional: Long, rules: HedgeRules): BigDecimal? {
        if (latestMargin == null || latestMargin.originalMarginTotal <= 0L || netShortNotional <= 0L) return null
        val floorAmount = BigDecimal(latestMargin.originalMarginTotal)
            .multiply(BigDecimal(rules.maintenanceFloorPct))
            .divide(HUNDRED)
        return BigDecimal(latestMargin.equity).subtract(floorAmount)
            .divide(BigDecimal(netShortNotional), 6, RoundingMode.HALF_UP)
    }

    /**
     * 加空資金：可動用 = 現金合計 ＋ 可出金；所需 > 可動用 ＋ 賣出上限時少加一口，直到夠或 0 口（沿用輔助 A）。
     * 說明書 v0.6「補保證金只能用現金」指從外部轉入的錢；期貨帳戶裡超過基準的權益加空時直接用（架構 6.9 v1.9 說明）。
     */
    private fun addShort(
        suggestedAddLots: Long,
        marginPerLot: Long,
        available: Long,
        sellCap: Long,
        originalMargin: Long,
        rules: HedgeRules
    ): AddShortFunding {
        val capacity = available + sellCap
        val requiredForSuggested = HedgeFundingCalculator.requiredFunding(suggestedAddLots, marginPerLot, rules.maintenanceBasePct)
        var affordable = 0L
        if (marginPerLot > 0L) {
            for (lots in suggestedAddLots downTo 1L) {
                if (HedgeFundingCalculator.requiredFunding(lots, marginPerLot, rules.maintenanceBasePct) <= capacity) {
                    affordable = lots
                    break
                }
            }
        }
        val requiredForAffordable = HedgeFundingCalculator.requiredFunding(affordable, marginPerLot, rules.maintenanceBasePct)
        return AddShortFunding(
            suggestedAddLots = suggestedAddLots,
            affordableAddLots = affordable,
            marginPerLot = marginPerLot,
            requiredForSuggested = requiredForSuggested,
            requiredForAffordable = requiredForAffordable,
            available = available,
            sellCap = sellCap,
            toSell = if (affordable > 0L) maxOf(0L, requiredForAffordable - available) else 0L,
            shortfall = if (marginPerLot > 0L) maxOf(0L, requiredForSuggested - capacity) else 0L,
            reserveTargetAfter = reserveTarget(originalMargin + affordable * marginPerLot, rules.reserveMultipleTimes100)
        )
    }

    private fun percentOf(amount: Long, pct: Long): Long =
        BigDecimal(amount).multiply(BigDecimal(pct)).divide(HUNDRED, 0, RoundingMode.HALF_UP).toLong()
}
