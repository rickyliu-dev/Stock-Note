package com.example.stock.core.data.quote

import com.example.stock.core.data.market.LastTradeDao
import com.example.stock.core.data.market.LastTradeEntity
import com.example.stock.core.domain.market.MarketPriceConverter
import com.example.stock.core.domain.quote.LastTrade
import com.example.stock.core.domain.quote.LastTradeSource
import com.example.stock.core.domain.quote.LastTradeStore
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.datetime.LocalDate

/** 存在 market_cache 的 last_trades，不動 stock_prices */
class RoomLastTradeStore @Inject constructor(private val dao: LastTradeDao) : LastTradeStore {

    override suspend fun load(symbols: Collection<String>): Map<String, LastTrade> {
        val wanted = symbols.toSet()
        return dao.findAll().filter { it.symbol in wanted }
            .mapNotNull { row -> toTrade(row)?.let { row.symbol to it } }
            .toMap()
    }

    override suspend fun save(trades: Map<String, LastTrade>) =
        dao.upsertAll(trades.map { (symbol, trade) ->
            LastTradeEntity(
                symbol = symbol,
                date = trade.date.toString(),
                priceTimes100 = MarketPriceConverter.toTimes100(trade.price),
                dataTime = trade.dataTime,
                time = trade.time,
                source = trade.source.name
            )
        })

    /** 不認得的來源（例如降版）略過，不要讓報價整個失敗 */
    private fun toTrade(row: LastTradeEntity): LastTrade? {
        val source = LastTradeSource.entries.find { it.name == row.source } ?: return null
        val price = BigDecimal.valueOf(row.priceTimes100, 2)
        return LastTrade(LocalDate.parse(row.date), price, row.dataTime, row.time, source)
    }
}
