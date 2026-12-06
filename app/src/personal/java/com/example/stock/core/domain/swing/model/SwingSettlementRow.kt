package com.example.stock.core.domain.swing.model

/** 總覽頁歷史清單的一季（卡 41） */
data class SwingSettlementRow(
    val settlement: SwingSettlement,
    val result: SwingSettlementResult,
    /** 0050 當季報酬率（bp），缺價格時為 null */
    val benchmarkReturnBp: Long?,
    val withdrawalWarning: SwingWithdrawalWarning?,
    /** 只有最後一季能修改、刪除 */
    val isLast: Boolean
)
