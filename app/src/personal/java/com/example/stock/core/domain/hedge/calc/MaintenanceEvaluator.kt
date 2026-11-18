package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.Maintenance
import com.example.stock.core.domain.hedge.model.MaintenanceStatus
import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/**
 * 維持率（避險功能架構 6.7）：
 * 維持率（%）= 權益數 ÷ 原始保證金合計 × 100；
 * 可出金金額 = max(0, 權益數 − 原始保證金合計 × 基準% ÷ 100)。
 *
 * 狀態判斷用整數乘法比較（權益數 × 100 與 原始保證金 × 百分比），不經過四捨五入。
 */
object MaintenanceEvaluator {

    private val HUNDRED = BigInteger.valueOf(100L)

    fun evaluate(equity: Long, originalMarginTotal: Long, rules: HedgeRules): Maintenance {
        if (originalMarginTotal <= 0L) {
            return Maintenance(ratioPct = null, withdrawable = 0L, status = MaintenanceStatus.NO_POSITION)
        }

        val scaledEquity = BigInteger.valueOf(equity).multiply(HUNDRED)
        val margin = BigInteger.valueOf(originalMarginTotal)
        val floor = margin.multiply(BigInteger.valueOf(rules.maintenanceFloorPct))
        val base = margin.multiply(BigInteger.valueOf(rules.maintenanceBasePct))

        val status = when {
            scaledEquity < floor -> MaintenanceStatus.MUST_TOP_UP
            scaledEquity < base -> MaintenanceStatus.BELOW_BASE
            else -> MaintenanceStatus.OK
        }

        // (權益數 × 100 − 原始保證金 × 基準%) ÷ 100，不足 1 元的部分捨去
        val surplus = scaledEquity.subtract(base)
        val withdrawable = if (surplus.signum() > 0) surplus.divide(HUNDRED).toLong() else 0L

        val ratioPct = BigDecimal(equity)
            .multiply(BigDecimal(100))
            .divide(BigDecimal(originalMarginTotal), 2, RoundingMode.HALF_UP)

        return Maintenance(ratioPct = ratioPct, withdrawable = withdrawable, status = status)
    }
}
