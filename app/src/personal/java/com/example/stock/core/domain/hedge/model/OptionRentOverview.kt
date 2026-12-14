package com.example.stock.core.domain.hedge.model

/**
 * 選擇權收租頁的全部資料（卡 57），由 ObserveOptionRentUseCase 算出。
 *
 * @param openRows 未平倉，進場日新的在前
 * @param closedRows 已平倉，出場日新的在前
 * @param cumulativeNetRent 累計淨收租（元）= 已平倉淨已實現損益合計（含虧損）
 * @param transfers 可花／買回現貨／捐款紀錄，日期新的在前
 * @param missingCoreTransferIds 買回紀錄裡，核心那筆現貨買進已經被刪掉的紀錄 id（畫面提醒）
 */
data class OptionRentOverview(
    val config: OptionRentConfig,
    val openRows: List<OptionSpreadRow>,
    val closedRows: List<OptionSpreadRow>,
    val budget: OptionRiskBudget,
    val cumulativeNetRent: Long,
    val allocation: OptionIncomeAllocation,
    val transfers: List<OptionIncomeTransfer>,
    val missingCoreTransferIds: Set<Long> = emptySet()
)
