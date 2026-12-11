package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.HedgeSymbolConfig
import com.example.stock.core.domain.hedge.model.CheckpointReset
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.PeriodTrades
import com.example.stock.core.domain.hedge.model.SpotHolding
import com.example.stock.core.domain.hedge.model.SpotTrade
import com.example.stock.core.domain.hedge.model.SpotTradeType
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import kotlinx.datetime.LocalDate

/**
 * 檢查點的增加金額與建議賣出（卡 55，資金規則 v1.0；架構 6.5b）。純計算，金額用整數與 BigDecimal。
 * 範圍和避險基礎（6.1）相同：新台幣帳戶、有勾選計入的「帳戶＋代號」，只是不乘權重。
 */
object CheckpointResetCalculator {

    private val BP_SCALE = BigDecimal(10_000)
    private val HUNDRED = BigInteger.valueOf(100L)

    /** 實際市值 = Σ（股數 × 現價），每檔先算、加總後才四捨五入到元 */
    fun actualMarketValue(holdings: List<SpotHolding>, configs: List<HedgeSymbolConfig>): Long {
        val included = includedKeys(configs)
        var total = BigDecimal.ZERO
        for (holding in holdings) {
            if (!holding.isHedgeCurrency) continue
            if ((holding.accountId to holding.symbol) !in included) continue
            total = total.add(holding.shares.multiply(holding.price))
        }
        return total.setScale(0, RoundingMode.HALF_UP).toLong()
    }

    /**
     * 期間買賣：同樣範圍、日期晚於 [lastRecordDate]、到 [today]（含）的交易（已確認 2：紀錄當天的交易算在上一次）。
     * 減資退回的現金算賣出。
     */
    fun periodTrades(
        trades: List<SpotTrade>,
        configs: List<HedgeSymbolConfig>,
        lastRecordDate: LocalDate,
        today: LocalDate
    ): PeriodTrades {
        val included = includedKeys(configs)
        var bought = BigDecimal.ZERO
        var sold = BigDecimal.ZERO
        for (trade in trades) {
            if (!SpotHolding.isHedgeCurrency(trade.currency)) continue
            if ((trade.accountId to trade.symbol) !in included) continue
            if (trade.date <= lastRecordDate || trade.date > today) continue
            when (trade.type) {
                SpotTradeType.BUY -> bought = bought.add(trade.amount)
                SpotTradeType.SELL, SpotTradeType.CAPITAL_REDUCTION -> sold = sold.add(trade.amount)
            }
        }
        return PeriodTrades(
            bought = bought.setScale(0, RoundingMode.HALF_UP).toLong(),
            sold = sold.setScale(0, RoundingMode.HALF_UP).toLong()
        )
    }

    /** 增加金額 = 現在 − 上次 − 期間買進 ＋ 期間賣出；沒有起點時 null */
    fun increase(lastActualMarketValue: Long?, actualMarketValue: Long, period: PeriodTrades): Long? =
        lastActualMarketValue?.let { actualMarketValue - it - period.bought + period.sold }

    /**
     * @param reachedTarget 總池 ≥ T（ReservePool.reachedTarget）
     * @param sellSymbolValue sellSymbol 持股市值（新台幣帳戶合計、不乘權重）
     * @param originalMarginTotal 目前未平倉部位 × 每口原始保證金；有契約的每口原始保證金是 0 時 null（已確認 6）
     * @param equity 最新維持率紀錄的權益；沒有紀錄時 null
     */
    fun calculate(
        lastActualMarketValue: Long?,
        actualMarketValue: Long,
        period: PeriodTrades,
        reachedTarget: Boolean,
        sellSymbolValue: Long,
        originalMarginTotal: Long?,
        equity: Long?,
        rules: HedgeRules
    ): CheckpointReset {
        val increase = increase(lastActualMarketValue, actualMarketValue, period)
        val sellBp = if (reachedTarget) rules.resetSellAtTargetBp else rules.resetSellBelowTargetBp
        val suggested = if (increase == null || increase <= 0L) 0L else
            BigDecimal(increase).multiply(BigDecimal(sellBp)).divide(BP_SCALE, 0, RoundingMode.HALF_UP).toLong()
        val sellCap = HedgeFundingCalculator.sellCap(sellSymbolValue, rules.sellCapBp)
        val sellNow = minOf(suggested, sellCap)

        val topUp = if (originalMarginTotal != null && equity != null) {
            // 原始保證金 × 基準% ÷ 100 − 權益，捨去到元
            val need = BigInteger.valueOf(originalMarginTotal).multiply(BigInteger.valueOf(rules.maintenanceBasePct))
                .subtract(BigInteger.valueOf(equity).multiply(HUNDRED))
                .divide(HUNDRED).toLong()
            minOf(sellNow, maxOf(0L, need))
        } else null

        return CheckpointReset(
            lastActualMarketValue = lastActualMarketValue,
            actualMarketValue = actualMarketValue,
            period = period,
            increase = increase,
            reachedTarget = reachedTarget,
            sellBp = sellBp,
            suggestedSell = suggested,
            sellCap = sellCap,
            sellNow = sellNow,
            deferred = suggested - sellNow,
            topUpFutures = topUp,
            toCash = topUp?.let { sellNow - it },
            isMarginPerLotMissing = originalMarginTotal == null,
            hasMarginRecord = equity != null
        )
    }

    private fun includedKeys(configs: List<HedgeSymbolConfig>): Set<Pair<Long, String>> =
        configs.filter { it.includeInExposure }.map { it.accountId to it.symbol }.toSet()
}
