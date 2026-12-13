package com.example.stock.core.domain.model

import com.example.stock.core.domain.lot.OpenLot

/**
 * 統一的庫存與損益模型
 */
data class StockPosition(
    val symbol: String,
    val name: String = "",
    val shares: Double = 0.0,
    val avgCost: Double = 0.0,
    val totalCost: Double = 0.0,
    val totalBuyAmount: Double = 0.0, // 累計買入總額 (含費用)
    val totalSellAmount: Double = 0.0, // 累計賣出總額 (扣除費用)
    val buyShares: Double = 0.0,
    val sellShares: Double = 0.0,
    val dividendAmount: Double = 0.0,
    val avgBuyPrice: Double = 0.0, // 純買入平均價 (不含費用)
    
    // 即時計算指標 (依據市價)
    val currentPrice: Double = 0.0,
    val yesterdayPrice: Double = 0.0,
    val marketValue: Double = 0.0, // 總市值 (毛)
    val netMarketValue: Double = 0.0, // 預估淨現值 (扣除賣出稅費)
    val yesterdayNetValue: Double = 0.0,
    
    // 損益
    val unrealizedProfit: Double = 0.0, // 未實現損益 (淨現值 - 剩餘成本)
    val realizedProfit: Double = 0.0, // 已實現損益
    val dailyProfit: Double = 0.0, // 今日損益
    val totalProfit: Double = 0.0, // 總損益 (含息與否由 UseCase 決定)

    // 每筆買入的預估損益 (key 為買入交易 id)；沒有報價時為空
    val lotProfits: Map<Long, LotProfit> = emptyMap(),

    // 還在手上的買入批次 (依沖銷方式扣過賣出)，不需要報價
    val openLots: List<OpenLot> = emptyList()
) {
    /**
     * 淨投入：買進總額 − 賣出總額，代表還壓在這檔股票上的本金
     * 賣出拿回的錢超過買進 (本金已全部收回) 時為 0，多拿回的部分反映在已實現損益
     */
    val netInvestment: Double
        get() = (totalBuyAmount - totalSellAmount).coerceAtLeast(0.0)

    /**
     * 累積模式的損益兩平價：股價回到這個價位時，累積損益約為 0
     * ＝（買進總額 − 賣出總額 − [含息時扣股息]）÷ 持有股數，最低 0
     * 未扣除未來賣出的手續費與稅，所以是概估值；沒有持股時為 0
     */
    fun cumulativeBreakEvenPrice(includeDividends: Boolean): Double {
        if (shares <= 0.0001) return 0.0
        val dividends = if (includeDividends) dividendAmount else 0.0
        return ((totalBuyAmount - totalSellAmount - dividends) / shares).coerceAtLeast(0.0)
    }
}