package com.example.stock.core.domain.model

/**
 * 一筆買入的預估損益 (像券商庫存明細那樣，不含股息)
 * profit = 現價 × 剩餘股數 − 預估賣出手續費 − 證交稅 − 剩餘成本
 * @param buyId 對應的買入交易 id
 * @param remainingShares 這筆買入還沒被賣出沖銷的股數
 * @param remainingCost 剩餘股數對應的成本 (含買進手續費)
 */
data class LotProfit(
    val buyId: Long,
    val remainingShares: Double,
    val remainingCost: Double,
    val profit: Double
) {
    /** 報酬率 (%)，以剩餘成本為分母 */
    val profitPercent: Double
        get() = if (remainingCost > 0.01) profit / remainingCost * 100 else 0.0
}
