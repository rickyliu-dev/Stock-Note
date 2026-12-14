package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionBudgetStatus
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionRiskBudget
import com.example.stock.core.domain.hedge.model.OptionSideBudget
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 收租的風險預算與組數試算（卡 57，架構 15.3；追蹤表「收租部位紀錄」第 5 列）。
 *
 * ```
 * Call 名目  = 避險基礎 ＋ 未平倉期貨多單名目        （追蹤表「避險比例總覽」B13）
 * Put 名目   = 淨空單名目                            （2026-12-14 決定：Put 靠避險空單）
 * 風險預算   = 名目 × 履約價距離幅度 × 虧損佔比上限   （預設 1% × 33.33%）
 * 使用率     = 這邊未平倉最大虧損 ÷ 風險預算
 * 還能開幾組 = floor(max(0, 預算 − 未平倉最大虧損) ÷ 每組最大虧損)
 * ```
 * Call、Put 分開算，各自只拿自己那邊的未平倉對照。
 */
object OptionRiskBudgetCalculator {

    private val NEAR_LIMIT = BigDecimal("0.8")

    fun budget(
        longNotional: Long,
        shortNotional: Long,
        openRows: List<OptionSpreadRow>,
        config: OptionRentConfig
    ): OptionRiskBudget = OptionRiskBudget(
        call = side(OptionSpreadType.CALL, longNotional, openRows, config),
        put = side(OptionSpreadType.PUT, shortNotional, openRows, config)
    )

    private fun side(
        type: OptionSpreadType,
        notional: Long,
        openRows: List<OptionSpreadRow>,
        config: OptionRentConfig
    ): OptionSideBudget {
        val budget = BigDecimal.valueOf(notional.coerceAtLeast(0L))
            .multiply(BigDecimal.valueOf(config.strikeDistanceBp))
            .multiply(BigDecimal.valueOf(config.lossShareBp))
            .movePointLeft(8)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
        val loss = openRows.filter { it.spread.isOpen && it.spread.type == type }.sumOf { it.figures.maxLoss }
        val usage = if (budget > 0L) {
            BigDecimal.valueOf(loss).divide(BigDecimal.valueOf(budget), 6, RoundingMode.HALF_UP)
        } else {
            null
        }
        val status = when {
            loss == 0L -> OptionBudgetStatus.NO_OPEN
            usage == null -> OptionBudgetStatus.OVER
            usage > BigDecimal.ONE -> OptionBudgetStatus.OVER
            usage > NEAR_LIMIT -> OptionBudgetStatus.NEAR_LIMIT
            else -> OptionBudgetStatus.WITHIN
        }
        return OptionSideBudget(
            type = type,
            notional = notional,
            budget = budget,
            openMaxLoss = loss,
            usage = usage,
            status = status,
            remaining = budget - loss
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
