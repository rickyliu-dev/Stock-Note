package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionBudgetStatus
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionRiskBudget
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 收租的風險預算與組數試算（卡 57，架構 15.3；追蹤表「收租部位紀錄」第 5 列）。
 *
 * ```
 * 長方名目   = 避險基礎 ＋ 未平倉期貨多單名目        （追蹤表「避險比例總覽」B13：勾選的現貨 × 權重 ＋ 期貨多方）
 * 風險預算   = 長方名目 × 履約價距離幅度 × 虧損佔比上限   （預設 1% × 33.33%）
 * 使用率     = Call 未平倉最大虧損 ÷ 風險預算
 * 還能開幾組 = floor(max(0, 預算 − Call 未平倉最大虧損) ÷ 每組最大虧損)
 * ```
 * 只有 Call 的最大虧損對照預算；Put 只顯示（追蹤表的做法）。
 */
object OptionRiskBudgetCalculator {

    private val NEAR_LIMIT = BigDecimal("0.8")

    fun budget(longNotional: Long, openRows: List<OptionSpreadRow>, config: OptionRentConfig): OptionRiskBudget {
        val budget = BigDecimal.valueOf(longNotional)
            .multiply(BigDecimal.valueOf(config.strikeDistanceBp))
            .multiply(BigDecimal.valueOf(config.lossShareBp))
            .movePointLeft(8)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
            .coerceAtLeast(0L)
        val open = openRows.filter { it.spread.isOpen }
        val callLoss = open.filter { it.spread.type == OptionSpreadType.CALL }.sumOf { it.figures.maxLoss }
        val putLoss = open.filter { it.spread.type == OptionSpreadType.PUT }.sumOf { it.figures.maxLoss }
        val usage = if (budget > 0L) {
            BigDecimal.valueOf(callLoss).divide(BigDecimal.valueOf(budget), 6, RoundingMode.HALF_UP)
        } else {
            null
        }
        val status = when {
            callLoss == 0L -> OptionBudgetStatus.NO_OPEN
            usage == null -> OptionBudgetStatus.OVER
            usage > BigDecimal.ONE -> OptionBudgetStatus.OVER
            usage > NEAR_LIMIT -> OptionBudgetStatus.NEAR_LIMIT
            else -> OptionBudgetStatus.WITHIN
        }
        return OptionRiskBudget(
            longNotional = longNotional,
            budget = budget,
            callOpenMaxLoss = callLoss,
            putOpenMaxLoss = putLoss,
            usage = usage,
            status = status,
            remaining = budget - callLoss
        )
    }

    /**
     * 剩下的預算還能開幾組。
     * @param maxLossPerSet 一組的最大虧損（元）；≤ 0 時無法試算，回傳 null
     */
    fun setsAvailable(remaining: Long, maxLossPerSet: Long): Long? {
        if (maxLossPerSet <= 0L) return null
        return remaining.coerceAtLeast(0L) / maxLossPerSet
    }
}
