package com.example.stock.core.domain.quote


data class StockQuote(
    val currentPrice: Double,
    val change: Double,
    val changePercent: Double
)
