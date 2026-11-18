package com.example.stock.core.domain.hedge.model

/** 期貨現價的來源（避險功能架構 5.3 的取用順序） */
enum class FuturesPriceSource {
    /** 手動輸入的現價 */
    MANUAL,

    /** 用 proxySymbol 的現貨報價概估（例如 SRF 用 0050） */
    PROXY,

    /** 都沒有，用進場價代替（未實現損益為 0，畫面要標示「無現價」） */
    OPEN_PRICE
}
