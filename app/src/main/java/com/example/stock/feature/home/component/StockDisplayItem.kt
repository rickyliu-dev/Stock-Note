package com.example.stock.feature.home.component

data class StockDisplayItem(
    val symbol: String,
    val name: String,
    val shares: Double,
    val currentPrice: Double,
    val change: Double,
    val changePercent: Double,
    val avgCost: Double,
    val profit: Double,
    val profitPercent: Double,
    val marketValue: Double, // 原始市值
    val subtitle: String? = null
)
