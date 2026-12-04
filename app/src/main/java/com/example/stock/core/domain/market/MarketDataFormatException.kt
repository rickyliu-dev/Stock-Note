package com.example.stock.core.domain.market

/** 回應內容不符合後端規格（不是 JSON、缺少必要欄位等） */
class MarketDataFormatException(message: String, cause: Throwable? = null) : Exception(message, cause)
