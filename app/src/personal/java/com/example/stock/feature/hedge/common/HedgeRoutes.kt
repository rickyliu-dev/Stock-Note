package com.example.stock.feature.hedge.common

/** 避險功能的一組路由。GRAPH 是整組的入口（首頁的避險按鈕導到這裡），進去的起始畫面是週檢視頁 */
object HedgeRoutes {
    const val GRAPH = "hedge"
    const val OVERVIEW = "hedge/overview"
    const val SYMBOLS = "hedge/symbols"
    const val FUTURES = "hedge/futures"
    const val HISTORY = "hedge/history"
    const val RULES = "hedge/rules"
    const val CONTRACTS = "hedge/contracts"
    const val SIMULATION = "hedge/simulation"
    const val CASH_ACCOUNTS = "hedge/cash-accounts"
    const val TRANSFERS = "hedge/transfers"
    const val OPTIONS = "hedge/options"
}
