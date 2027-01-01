package com.example.stock.core.domain.swing.model

/**
 * 現在把持股全部賣掉要付的手續費與證交稅（2027-01-01 使用者決定：季結算的庫存價值 G 要先扣掉，才會和首頁的庫存損益一樣）。
 *
 * @param amount 預估賣出成本（新台幣元），算法和核心首頁的預扣相同
 * @param estimatedStocks 查不到那天收盤價、改用平均成本估算的股票名稱；畫面要說明，不能默默帶過
 */
data class SwingSellCost(
    val amount: Long,
    val estimatedStocks: List<String> = emptyList()
) {
    companion object {
        val NONE = SwingSellCost(0L)
    }
}
