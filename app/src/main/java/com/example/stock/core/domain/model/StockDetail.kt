package com.example.stock.core.domain.model

data class StockDetail(
    val currentPrice: Double,
    // 漲跌金額
    val change: Double,
    // 漲跌幅 %
    val changePercent: Double
)
