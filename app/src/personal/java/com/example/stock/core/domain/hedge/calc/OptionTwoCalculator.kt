package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.OptionTwoResult
import com.example.stock.core.domain.hedge.model.ReservePool
import com.example.stock.core.domain.hedge.model.SpotPurchase
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 選擇 2（出金買現貨）試算（輔助 B，避險功能架構 6.8）。可以組合買進多檔：
 * 新避險基礎 = 目前基礎 ＋ Σ（買進金額 × 權重）。沒勾選計入的標的權重視為 0。
 * 只做計算；金額與可買回上限的檢查在 SimulateOptionTwoUseCase。
 */
object OptionTwoCalculator {

    private val HUNDRED = BigDecimal(100)

    /** 避險基礎增加的部分：每檔先算加權金額，全部加總後才四捨五入到元 */
    fun addedBase(purchases: List<SpotPurchase>): Long {
        var total = BigDecimal.ZERO
        for (purchase in purchases) {
            if (!purchase.countsTowardBase) continue
            total = total.add(
                BigDecimal(purchase.amount).multiply(BigDecimal(purchase.weightTimes100)).divide(HUNDRED)
            )
        }
        return total.setScale(0, RoundingMode.HALF_UP).toLong()
    }

    fun simulate(
        baseValue: Long,
        netShortNotional: Long,
        pool: ReservePool,
        purchases: List<SpotPurchase>,
        rules: HedgeRules
    ): OptionTwoResult {
        val added = addedBase(purchases)
        val baseAfter = baseValue + added
        val total = purchases.sumOf { it.amount }
        // 先用現金帳戶，不夠才從期貨出金（說明書 v0.6 第五節）
        val fromCash = minOf(total, maxOf(0L, pool.cashTotal))
        return OptionTwoResult(
            totalAmount = total,
            withdrawable = pool.withdrawable,
            buyable = pool.buyable,
            fromCash = fromCash,
            fromWithdraw = total - fromCash,
            hasMarginRecord = pool.hasMarginRecord,
            addedBase = added,
            baseBefore = baseValue,
            baseAfter = baseAfter,
            netShortNotional = netShortNotional,
            ratioBefore = HedgeRatioEvaluator.evaluate(netShortNotional, baseValue, rules),
            ratioAfter = HedgeRatioEvaluator.evaluate(netShortNotional, baseAfter, rules),
            safeToTake = pool.safeToTake
        )
    }
}
