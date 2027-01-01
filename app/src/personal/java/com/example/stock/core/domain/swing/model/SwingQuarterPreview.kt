package com.example.stock.core.domain.swing.model

/**
 * 進行中這一季的即時試算（卡 41）：用目前現金與預扣賣出成本後的市值，M 先當 0
 * @param movedStocks C 裡有多少是換帳戶的股票（移入 +、移出 −，照移動當天市值預扣賣出成本）
 */
data class SwingQuarterPreview(
    val quarter: SwingQuarter,
    val input: SwingSettlementInput,
    val result: SwingSettlementResult,
    val values: SwingAccountValues,
    val movedStocks: Long = 0L
)
