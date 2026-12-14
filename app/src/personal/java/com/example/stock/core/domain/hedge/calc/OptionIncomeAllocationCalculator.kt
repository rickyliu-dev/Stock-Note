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
 * 可動用額度 = 收租收入 − 累計提領 − 累計回補
 * 應提領欠額 = 收租收入 × 提領比例 − 累計提領
 * 應回補欠額 = 收租收入 × (1 − 提領比例) − 累計回補
 * 價差虧損   = Σ 淨已實現損益 < 0（只顯示）
 * ```
 * 價差虧損和避險空單虧損一樣（2026-12-14 決定）：在期貨權益數裡，由維持率補回、檢查點賣現貨先補期貨，
 * 不從分配扣。追蹤表的「取利實收」「配對虧損」「期貨取利」都不用。
 * 提領那一份四捨五入到元，回補拿剩下的，兩份加起來一定等於收租收入。
 */
object OptionIncomeAllocationCalculator {

    fun allocate(
        spreads: List<OptionSpread>,
        transfers: List<OptionIncomeTransfer>,
        withdrawBp: Long
    ): OptionIncomeAllocation {
        val lossTotal = spreads.sumOf { (it.realizedPnl ?: 0L).coerceAtMost(0L) }
        val rentIncome = spreads.sumOf { (it.realizedPnl ?: 0L).coerceAtLeast(0L) }
        val withdrawn = transfers.filter { it.kind == OptionIncomeTransferKind.WITHDRAW }.sumOf { it.amount }
        val replenished = transfers.filter { it.kind == OptionIncomeTransferKind.REPLENISH }.sumOf { it.amount }
        val base = rentIncome
        val withdrawShare = BigDecimal.valueOf(base)
            .multiply(BigDecimal.valueOf(withdrawBp.coerceIn(0L, 10_000L)))
            .movePointLeft(4)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
        val replenishShare = base - withdrawShare
        return OptionIncomeAllocation(
            lossTotal = lossTotal,
            rentIncome = rentIncome,
            withdrawn = withdrawn,
            replenished = replenished,
            available = base - withdrawn - replenished,
            withdrawOwed = withdrawShare - withdrawn,
            replenishOwed = replenishShare - replenished
        )
    }
}
