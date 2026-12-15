package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.ClosedPortion
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesPriceSource
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.OptionThreeEligibility
import com.example.stock.core.domain.hedge.model.OptionThreeResult
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 選擇 3（平倉鎖利）試算（輔助 B，避險功能架構 6.8）。只做計算，不改任何部位。
 */
object OptionThreeCalculator {

    private val BP_SCALE = BigDecimal(10_000)
    private const val RATIO_SCALE = 10

    /**
     * 是否開放：每口名目 ÷ 避險基礎 ≤ 門檻（等於也開放）。
     * 用「每口名目 × 10000 ≤ 避險基礎 × 門檻」比較，不經過四捨五入。
     */
    fun eligibility(notionalPerLot: BigDecimal?, baseValue: Long, rules: HedgeRules): OptionThreeEligibility {
        if (notionalPerLot == null || notionalPerLot.signum() <= 0 || baseValue <= 0L) {
            return OptionThreeEligibility(false, notionalPerLot, null, rules.optionThreeMaxBp)
        }
        val base = BigDecimal(baseValue)
        val isOpen = notionalPerLot.multiply(BP_SCALE) <= base.multiply(BigDecimal(rules.optionThreeMaxBp))
        return OptionThreeEligibility(
            isOpen = isOpen,
            notionalPerLot = notionalPerLot,
            perLotRatio = notionalPerLot.divide(base, RATIO_SCALE, RoundingMode.HALF_UP),
            thresholdBp = rules.optionThreeMaxBp
        )
    }

    /**
     * 平倉順序（2026-11-18 決定）：先看契約月份，近月先；同月份裡進場日最早的先；再依 id。
     * 這樣才能和期貨帳戶實際的平倉順序對齊。
     */
    fun closingOrder(openValuations: List<FuturesPositionValuation>): List<FuturesPositionValuation> =
        openValuations
            .filter { it.position.isOpen && it.position.side == FuturesSide.SHORT && !it.isUncomputable && it.price != null }
            .sortedWith(
                compareBy<FuturesPositionValuation>(
                    { it.position.contractMonth },
                    { it.position.openDate },
                    { it.position.id }
                )
            )

    /** 可以平的空單口數合計（契約設定找不到的部位不算） */
    fun closableLots(openValuations: List<FuturesPositionValuation>): Long =
        closingOrder(openValuations).sumOf { it.position.lots }

    /**
     * 平掉 [closeLots] 口後的結果。呼叫前要先確認 closeLots 在 1 到 [closableLots] 之間。
     */
    fun simulate(
        openValuations: List<FuturesPositionValuation>,
        closeLots: Long,
        baseValue: Long,
        netShortBefore: Long,
        rules: HedgeRules
    ): OptionThreeResult {
        var remaining = closeLots
        val portions = mutableListOf<ClosedPortion>()
        for (valuation in closingOrder(openValuations)) {
            if (remaining <= 0L) break
            val spec = valuation.spec ?: continue
            val price = valuation.price ?: continue
            val lots = minOf(remaining, valuation.position.lots)
            val portion = FuturesPositionSplitter.portion(valuation.position, lots)
            portions += ClosedPortion(
                position = valuation.position,
                lots = lots,
                price = price,
                notional = ShortNotionalCalculator.notional(price.priceTimes100, spec.multiplier, lots)
                    .setScale(0, RoundingMode.HALF_UP)
                    .toLong(),
                profit = FuturesPnlCalculator.unrealized(portion, price.priceTimes100, spec.multiplier)
            )
            remaining -= lots
        }

        val netAfter = maxOf(0L, netShortBefore - portions.sumOf { it.notional })
        return OptionThreeResult(
            closeLots = closeLots,
            portions = portions,
            netShortBefore = netShortBefore,
            netShortAfter = netAfter,
            ratioBefore = HedgeRatioEvaluator.evaluate(netShortBefore, baseValue, rules),
            ratioAfter = HedgeRatioEvaluator.evaluate(netAfter, baseValue, rules),
            lockedProfit = portions.sumOf { it.profit },
            hasPositionWithoutPrice = portions.any { it.price.source == FuturesPriceSource.OPEN_PRICE }
        )
    }
}
