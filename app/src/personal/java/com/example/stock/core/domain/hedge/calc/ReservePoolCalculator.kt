package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.AddShortFunding
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.MaintenanceAction
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.ReservePool
import com.example.stock.core.domain.hedge.model.ReservePoolClaims
import com.example.stock.core.domain.hedge.model.SpotHolding
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 備用金池（架構 6.9，卡 29；說明書 v0.6 第六節）。純計算，金額用整數與 BigDecimal，不用 Double。
 * 所有比例、倍數都從 [HedgeRules] 讀；卡 53 起 T = 避險基礎 × reserveTargetBp。取代輔助 A 的 [HedgeFundingCalculator]（保留水位 = 名目 × 10%）。
 */
object ReservePoolCalculator {

    private val HUNDRED = BigDecimal(100)
    private val BP_BASE = BigDecimal(10_000)

    /**
     * T = 避險基礎 × 比例 ÷ 10000（比例存 bp），四捨五入到元（卡 53，資金規則 v1.0）。
     * v1.8～v1.14（卡 29）的作法是原始保證金合計 × 倍數，卡 53 起停用。
     */
    fun reserveTarget(baseValue: Long, reserveTargetBp: Long): Long =
        BigDecimal(baseValue)
            .multiply(BigDecimal(reserveTargetBp))
            .divide(BP_BASE, 0, RoundingMode.HALF_UP)
            .toLong()

    /** 達成率 = 總池 ÷ T（比例，例如 0.4066 = 40.66%）；T ≤ 0 時 null，不除以 0 */
    fun achievementRate(pool: Long, reserveTarget: Long): BigDecimal? =
        if (reserveTarget <= 0L) null
        else BigDecimal(pool).divide(BigDecimal(reserveTarget), 6, RoundingMode.HALF_UP)

    /**
     * @param cashTotal 參與避險的現金帳戶現金合計
     * @param baseValue 避險基礎（加權市值，6.1）；T 用它算
     * @param latestMargin 最新一筆維持率紀錄，權益已經加減輸入後的出入金；沒有時 null（權益、原始保證金當 0）
     * @param netShortNotional 淨空單名目（算距下限的漲幅）
     * @param hasCashAccount 有沒有勾選任何現金帳戶
     * @param suggestedAddLots 建議要加的口數；不用加空時 0
     * @param marginPerLot 加空契約的每口原始保證金
     * @param claims 池子裡已經有用途的收租錢；還沒花的可花從可買回扣
     */
    fun calculate(
        cashTotal: Long,
        baseValue: Long,
        latestMargin: MarginRecord?,
        netShortNotional: Long,
        holdings: List<SpotHolding>,
        rules: HedgeRules,
        hasCashAccount: Boolean,
        suggestedAddLots: Long = 0L,
        marginPerLot: Long = 0L,
        claims: ReservePoolClaims = ReservePoolClaims.NONE
    ): ReservePool {
        val equity = latestMargin?.equity ?: 0L
        val originalMargin = latestMargin?.originalMarginTotal ?: 0L
        val withdrawable = if (latestMargin == null) 0L else
            MaintenanceEvaluator.evaluate(equity, originalMargin, rules).withdrawable

        val pool = equity + cashTotal
        val target = reserveTarget(baseValue, rules.reserveTargetBp)
        val difference = pool - target
        val buyable = maxOf(0L, difference - claims.unspent)
        val buyFromCash = minOf(buyable, maxOf(0L, cashTotal))
        val gap = if (difference < 0L) -difference else 0L

        val sellCap = HedgeFundingCalculator.sellCap(
            HedgeFundingCalculator.sellSymbolMarketValue(holdings, rules.sellSymbol),
            rules.sellCapBp
        )

        return ReservePool(
            cashTotal = cashTotal,
            equity = equity,
            originalMarginTotal = originalMargin,
            withdrawable = withdrawable,
            baseValue = baseValue,
            pool = pool,
            reserveTarget = target,
            achievementRate = achievementRate(pool, target),
            difference = difference,
            buyFromCash = buyFromCash,
            buyFromWithdraw = buyable - buyFromCash,
            gap = gap,
            sellReference = minOf(sellCap, gap),
            distanceToFloor = distanceToFloor(latestMargin, netShortNotional, rules),
            hasMarginRecord = latestMargin != null,
            hasCashAccount = hasCashAccount,
            addShort = if (suggestedAddLots > 0L) {
                addShort(suggestedAddLots, marginPerLot, cashTotal + withdrawable, sellCap, rules)
            } else null,
            claims = claims,
            safeToTake = safeToTake(cashTotal, latestMargin, withdrawable, rules, claims)
        )
    }

    /**
     * 不壓低維持率最多能拿多少（2026-12-30）= 現金合計 ＋ 期貨可拿的 − 要補回維持率的 − 還沒花的可花，最少 0。
     * 沒有部位（原始保證金 0）時沒有維持率要顧，權益都能拿。
     */
    private fun safeToTake(
        cashTotal: Long,
        latestMargin: MarginRecord?,
        withdrawable: Long,
        rules: HedgeRules,
        claims: ReservePoolClaims
    ): Long {
        val fromFutures = when {
            latestMargin == null -> 0L
            latestMargin.originalMarginTotal <= 0L -> maxOf(0L, latestMargin.equity)
            else -> withdrawable
        }
        val topUp = latestMargin?.let {
            MaintenanceActionCalculator.calculate(it.equity, it.originalMarginTotal, cashTotal, sellSymbolValue = 0L, rules)
        } as? MaintenanceAction.TopUp
        return maxOf(0L, cashTotal + fromFutures - (topUp?.required ?: 0L) - claims.unspent)
    }

    /**
     * 想買完還剛好達標時，權重 1 的現貨（例如 0050）最多買多少：買進後避險基礎變大，目標也跟著變高。
     * 買 x 之後要 總池 − x − 還沒花的可花 ≥ T ＋ x × 比例，所以 x = 可買回 ÷ (1 ＋ 比例)，不足 1 元捨去。
     */
    fun buyableKeepingTarget(buyable: Long, reserveTargetBp: Long): Long =
        BigDecimal(buyable).multiply(BP_BASE)
            .divide(BP_BASE + BigDecimal(reserveTargetBp), 0, RoundingMode.DOWN)
            .toLong()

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
            shortfall = if (marginPerLot > 0L) maxOf(0L, requiredForSuggested - capacity) else 0L
        )
    }
}
