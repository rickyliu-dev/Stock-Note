package com.example.stock.feature.detail.component

data class StockSummary(
    val remainingShares: Double = 0.0,
    val avgCost: Double = 0.0,
    val totalBuyAmount: Double = 0.0,
    val totalSellAmount: Double = 0.0,
    val dividendAmount: Double = 0.0,
    val currentPrice: Double = 0.0,
    val yesterdayPrice: Double = 0.0,
    val buyShares: Double = 0.0,
    val sellShares: Double = 0.0,
    val avgBuyAmount: Double = 0.0, // 不含費用的買入價款
    val netMarketValue: Double = 0.0,
    val yesterdayNetValue: Double = 0.0
)
