package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionRentOverview
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadRow

/** 把價差、設定、取利／提領／回補與長方、淨空單名目組成選擇權收租頁的資料（卡 57）。純函式，ObserveOptionRentUseCase 用 */
object OptionRentOverviewBuilder {

    fun build(
        spreads: List<OptionSpread>,
        config: OptionRentConfig,
        transfers: List<OptionIncomeTransfer>,
        longNotional: Long,
        shortNotional: Long
    ): OptionRentOverview {
        val rows = spreads.map { OptionSpreadRow(it, OptionSpreadCalculator.figures(it, config.pointValue)) }
        val openRows = rows.filter { it.spread.isOpen }
            .sortedWith(compareByDescending<OptionSpreadRow> { it.spread.openDate }.thenByDescending { it.spread.id })
        val closedRows = rows.filter { !it.spread.isOpen }
            .sortedWith(compareByDescending<OptionSpreadRow> { it.spread.closeDate }.thenByDescending { it.spread.id })
        return OptionRentOverview(
            config = config,
            openRows = openRows,
            closedRows = closedRows,
            budget = OptionRiskBudgetCalculator.budget(longNotional, shortNotional, openRows, config),
            cumulativeNetRent = closedRows.sumOf { it.spread.realizedPnl ?: 0L },
            allocation = OptionIncomeAllocationCalculator.allocate(spreads, transfers, config.withdrawBp),
            transfers = transfers.sortedWith(compareByDescending<OptionIncomeTransfer> { it.date }.thenByDescending { it.id })
        )
    }
}
