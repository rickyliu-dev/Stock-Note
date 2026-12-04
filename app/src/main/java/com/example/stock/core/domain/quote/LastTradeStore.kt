package com.example.stock.core.domain.quote

/** 上一次成交價的持久化，每個代號只留最新一筆 */
interface LastTradeStore {
    suspend fun load(symbols: Collection<String>): Map<String, LastTrade>

    suspend fun save(trades: Map<String, LastTrade>)
}
