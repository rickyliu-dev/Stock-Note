package com.example.stock.core.domain.swing.model

import kotlinx.datetime.LocalDate

/**
 * 一季已存的結算紀錄（凍結值，卡 41）。D～N 由 SwingSettlementCalculator 從 [input] 算出。
 * 0050 價格是 ×100 的整數，沒有資料時為 null。
 */
data class SwingSettlement(
    /** 這一季是哪個帳戶的：核心帳戶 id，或 [SwingRecordOwner] 的特別值 */
    val accountId: Long,
    val quarter: SwingQuarter,
    val input: SwingSettlementInput,
    val benchmarkStartPriceTimes100: Long?,
    val benchmarkEndPriceTimes100: Long?,
    val settledDate: LocalDate,
    val allocations: List<SwingAllocationLine>
)

/** 只留某個帳戶的結算，由舊到新（每個帳戶各自一條，2026-12-30） */
fun List<SwingSettlement>.ofAccount(accountId: Long): List<SwingSettlement> =
    filter { it.accountId == accountId }.sortedBy { it.quarter }
