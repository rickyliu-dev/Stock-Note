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
    /** 整體資產（含避險，2026-12-18）：期貨權益＋現金＋選的帳戶股票現值的區間漲跌 */
    const val TOTAL_ASSET = "hedge/total-asset"
    /** 質押和貸款（2026-12-18）：負債紀錄，整體資產頁用它算淨值 */
    const val DEBTS = "hedge/debts"
    /** 避險設定（右上角齒輪，2026-12-14 改版）；選擇權收租改成避險頁的分頁，不再有自己的路由 */
    const val SETTINGS = "hedge/settings"
}
