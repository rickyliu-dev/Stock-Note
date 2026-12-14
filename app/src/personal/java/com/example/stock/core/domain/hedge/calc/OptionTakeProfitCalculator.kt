package com.example.stock.core.domain.hedge.calc

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 突破點位後賣現貨取利（卡 57，2026-12-14 決定）。App 自己算，不靠追蹤表。
 *
 * ```
 * 建議取利 = 這組最大虧損（已扣收到的權利金）× 取利倍數（預設 2）
 * 預留金   = min(取利實收, 最大虧損)
 * ```
 * 例：寬 40 點、收 10 點、1 組 → 最大虧損 1,500；建議取利 3,000；預留 1,500，可用 1,500（可花 750、買回 750）。
 */
object OptionTakeProfitCalculator {

    fun suggested(maxLoss: Long, multipleTimes100: Long): Long =
        BigDecimal.valueOf(maxLoss.coerceAtLeast(0L))
            .multiply(BigDecimal.valueOf(multipleTimes100.coerceAtLeast(0L)))
            .movePointLeft(2)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()

    fun reserve(takeProfit: Long, maxLoss: Long): Long =
        minOf(takeProfit.coerceAtLeast(0L), maxLoss.coerceAtLeast(0L))
}
