package com.example.stock.core.domain.hedge.model

/**
 * 期交所 OpenAPI 的保證金一覽表（卡 30）；[path] 接在 https://openapi.taifex.com.tw/v1/ 後面。
 * 一般個股期貨的表（SingleStockFuturesMargining）只公布保證金「比例」（例如 20.25%），沒有金額，所以不用（2026-11-22 實測）。
 */
enum class TaifexMarginTable(val path: String, val label: String) {
    STOCK_FUTURES_ETF("SingleStockFuturesETFMargining", "股票期貨（ETF）"),
    INDEX_FUTURES("IndexFuturesAndOptionsMargining", "股價指數期貨")
}
