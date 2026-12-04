package com.example.stock.core.domain.quote

/** 一檔報價，用 Double 是為了和核心既有的 stock_prices 一致 */
data class PriceQuote(val price: Double, val change: Double, val changePercent: Double)
