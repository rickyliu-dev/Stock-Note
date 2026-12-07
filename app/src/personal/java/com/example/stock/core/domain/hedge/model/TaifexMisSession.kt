package com.example.stock.core.domain.hedge.model

/**
 * 期交所 MIS 的交易時段（雜項 24 第二段），對應 getQuoteList 的 MarketType。
 *
 * @param marketType 送給 MIS 的 MarketType
 */
enum class TaifexMisSession(val marketType: String) {
    /** 一般交易時段（日盤）08:45–13:45 */
    DAY("0"),

    /** 盤後交易時段（夜盤）15:00–隔日 05:00 */
    NIGHT("1")
}
