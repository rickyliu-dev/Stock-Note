package com.example.stock.core.data.quote

import com.example.stock.core.domain.quote.LastTrade
import com.example.stock.core.domain.quote.LastTradeStore
import java.io.IOException

class FakeLastTradeStore : LastTradeStore {
    val saved = mutableMapOf<String, LastTrade>()
    var saveCount = 0
    var isBroken = false

    override suspend fun load(symbols: Collection<String>): Map<String, LastTrade> {
        if (isBroken) throw IOException("壞掉")
        return saved.filterKeys { it in symbols }
    }

    override suspend fun save(trades: Map<String, LastTrade>) {
        if (isBroken) throw IOException("壞掉")
        saveCount++
        saved += trades
    }
}
