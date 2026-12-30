package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionRentOverview
import com.example.stock.core.domain.hedge.model.OptionReserveClear
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadRow

/** 把價差、設定、可花／買回／捐款紀錄、虧損準備歸零紀錄與長方、淨空單名目組成選擇權收租頁的資料（卡 57）。純函式，ObserveOptionRentUseCase 用；year 是今年，算捐款進度 */
object OptionRentOverviewBuilder {

    fun build(
        spreads: List<OptionSpread>,
        config: OptionRentConfig,
        transfers: List<OptionIncomeTransfer>,
        longNotional: Long,
        shortNotional: Long,
        year: Int,
        reserveClears: List<OptionReserveClear> = emptyList()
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
            allocation = OptionIncomeAllocationCalculator.allocate(rows, transfers, config, year, reserveClears),
            // 以前的買回紀錄留在資料庫，畫面不再用（2026-12-30）
            transfers = transfers.filter { it.kind != OptionIncomeTransferKind.BUY_BACK }.sortedWith(compareByDescending<OptionIncomeTransfer> { it.date }.thenByDescending { it.id }),
            reserveClears = reserveClears.sortedWith(compareByDescending<OptionReserveClear> { it.date }.thenByDescending { it.id })
        )
    }
}
