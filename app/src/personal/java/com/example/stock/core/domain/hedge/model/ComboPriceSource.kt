package com.example.stock.core.domain.hedge.model

/** 組合建議用的每口名目從哪個價格來（雜項 23） */
enum class ComboPriceSource {
    /** 手上這個契約月份最遠的空單採用的現價 */
    POSITION,

    /** 期交所日行情的近月價格（預估結算日還沒過、最快結算的月份） */
    NEAR_MONTH,

    /** 沒有近月價格時用 proxy 現貨報價概估（SRF → 0050） */
    PROXY
}
