package com.example.stock.core.domain.quote

/** 顯示的價格是從哪裡來的 */
enum class QuoteSource {
    /** MIS 的 z */
    TRADE,

    /** MIS 的 trade，或同一個交易日記下來的上一次成交 */
    LAST_TRADE,

    /** 買賣第一檔的中間價 */
    MID,

    PREVIOUS_CLOSE,

    /** 沒有新的價格，保留原本的 */
    KEPT,

    /** 後端的收盤資料 */
    CLOSE,

    /** 備援（Yahoo） */
    FALLBACK
}
