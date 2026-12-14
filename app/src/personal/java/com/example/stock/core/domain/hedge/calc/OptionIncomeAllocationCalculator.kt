package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionIncomeAllocation
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.model.OptionSpread
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 收租的資金分配（卡 57，架構 15.4；追蹤表「資金分配」頁第 5 列）。
 *
 * ```
 * 收租收入   = Σ 淨已實現損益 > 0
 * 價差虧損   = Σ 淨已實現損益 < 0
 * 基數       = 取利實收 ＋ 價差虧損 ＋ 收租收入
 * 可動用額度 = 基數 − 累計提領 − 累計回補
 * 應提領欠額 = max(0, 基數) × 提領比例 − 累計提領
 * 應回補欠額 = max(0, 基數) × (1 − 提領比例) − 累計回補
 * ```
 * 價差虧損要扣（2026-12-14 決定，和追蹤表一樣）：漲過 SC 時從 00685L 賣現貨取利，取利要大於 OP 損失，
 * 「取利 − 損失」才是可用餘額。沒有期貨取利（以前的做法不再用）。
 * 提領那一份四捨五入到元，回補拿剩下的，兩份加起來一定等於基數。
 */
object OptionIncomeAllocationCalculator {

    fun allocate(
        spreads: List<OptionSpread>,
        transfers: List<OptionIncomeTransfer>,
        withdrawBp: Long
    ): OptionIncomeAllocation {
        val lossTotal = spreads.sumOf { (it.realizedPnl ?: 0L).coerceAtMost(0L) }
        val rentIncome = spreads.sumOf { (it.realizedPnl ?: 0L).coerceAtLeast(0L) }
        fun total(kind: OptionIncomeTransferKind) = transfers.filter { it.kind == kind }.sumOf { it.amount }
        val takeProfit = total(OptionIncomeTransferKind.TAKE_PROFIT)
        val withdrawn = total(OptionIncomeTransferKind.WITHDRAW)
        val replenished = total(OptionIncomeTransferKind.REPLENISH)
        val base = takeProfit + lossTotal + rentIncome
        val shareBase = base.coerceAtLeast(0L)
        val withdrawShare = BigDecimal.valueOf(shareBase)
            .multiply(BigDecimal.valueOf(withdrawBp.coerceIn(0L, 10_000L)))
            .movePointLeft(4)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
        val replenishShare = shareBase - withdrawShare
        return OptionIncomeAllocation(
            takeProfit = takeProfit,
            lossTotal = lossTotal,
            rentIncome = rentIncome,
            base = base,
            uncoveredLoss = (-(takeProfit + lossTotal)).coerceAtLeast(0L),
            withdrawn = withdrawn,
            replenished = replenished,
            available = base - withdrawn - replenished,
            withdrawOwed = withdrawShare - withdrawn,
            replenishOwed = replenishShare - replenished
        )
    }
}
