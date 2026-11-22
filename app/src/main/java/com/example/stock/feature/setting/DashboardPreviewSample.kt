package com.example.stock.feature.setting

import com.example.stock.core.domain.model.StockPosition

/**
 * 「自訂儀表板版面」預覽用的示範持股 (固定數字，不讀資料庫)
 * 數字彼此大致吻合：淨投入 39,000、含息損益兩平價 37.50
 */
object DashboardPreviewSample {

    const val HOLDING_DAYS = 365

    val position = StockPosition(
        symbol = "PREVIEW",
        name = "示範股票",
        shares = 1_000.0,
        avgCost = 39.33,
        totalCost = 39_327.0,
        totalBuyAmount = 45_000.0,
        totalSellAmount = 6_000.0,
        buyShares = 1_150.0,
        sellShares = 150.0,
        dividendAmount = 1_500.0,
        avgBuyPrice = 39.10,
        currentPrice = 47.0,
        yesterdayPrice = 48.0,
        marketValue = 47_000.0,
        netMarketValue = 46_800.0,
        yesterdayNetValue = 47_800.0,
        unrealizedProfit = 7_473.0,
        realizedProfit = 850.0,
        dailyProfit = -1_000.0
    )
}
