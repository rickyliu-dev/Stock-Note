package com.example.stock.core.domain.quote

/** 上一次的成交價是從 MIS 的哪個欄位來的 */
enum class LastTradeSource {
    /** z：這一刻的成交 */
    CURRENT,

    /** trade：最後一筆成交 */
    LAST
}
