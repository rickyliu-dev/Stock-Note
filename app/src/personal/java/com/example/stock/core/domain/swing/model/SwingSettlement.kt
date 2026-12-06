package com.example.stock.core.domain.swing.model

import kotlinx.datetime.LocalDate

/**
 * 一季已存的結算紀錄（凍結值，卡 41）。D～N 由 SwingSettlementCalculator 從 [input] 算出。
 * 0050 價格是 ×100 的整數，沒有資料時為 null。
 */
data class SwingSettlement(
    val quarter: SwingQuarter,
    val input: SwingSettlementInput,
    val benchmarkStartPriceTimes100: Long?,
    val benchmarkEndPriceTimes100: Long?,
    val settledDate: LocalDate,
    val allocations: List<SwingAllocationLine>
)
