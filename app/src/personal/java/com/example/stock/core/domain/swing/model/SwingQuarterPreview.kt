package com.example.stock.core.domain.swing.model

/** 進行中這一季的即時試算（卡 41）：用目前現金與市值，M 先當 0 */
data class SwingQuarterPreview(
    val quarter: SwingQuarter,
    val input: SwingSettlementInput,
    val result: SwingSettlementResult,
    val values: SwingAccountValues
)
