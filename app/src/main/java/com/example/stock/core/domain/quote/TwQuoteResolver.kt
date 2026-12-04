package com.example.stock.core.domain.quote

import com.example.stock.core.domain.market.DailyClose
import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/** 把 MIS 報價、收盤換成顯示用的報價。純函式 */
object TwQuoteResolver {

    /**
     * 成交價依序用：MIS 的成交價 → 買賣第一檔的中間價 → 同一個交易日上一次的成交價 → 既有的快取（原樣保留）→ 昨收（漲跌 0）。
     *
     * 昨收不可以蓋掉既有的價格：那會讓盤中大漲的股票顯示成平盤。
     * 試撮時只採用當天最後一筆真正的成交，不用買賣價（由 [MisQuote] 負責）。
     * @param lastTrade 同一個交易日、記憶體裡上一次的成交價
     */
    fun fromMis(quote: MisQuote, lastTrade: BigDecimal?, cached: PriceQuote?): PriceQuote? =
        resolve(quote, lastTrade, null, cached)?.quote

    /** 同 [fromMis]，另外帶出來源與時間 */
    fun resolveMis(quote: MisQuote, lastTrade: LastTrade?, cached: PriceQuote?): ResolvedQuote? =
        resolve(quote, lastTrade?.price, lastTrade?.time, cached)

    /** 收盤，另外帶出來源與日期 */
    fun resolveClose(close: DailyClose, date: LocalDate): ResolvedQuote? =
        fromClose(close)?.let { ResolvedQuote(it, QuoteOrigin(it.price, QuoteSource.CLOSE, date)) }

    private fun resolve(
        quote: MisQuote,
        lastTrade: BigDecimal?,
        lastTradeTime: String?,
        cached: PriceQuote?
    ): ResolvedQuote? {
        val previousClose = quote.previousClose
        fun traded(price: BigDecimal, source: QuoteSource, time: String?): ResolvedQuote {
            val result = of(price, if (previousClose == null) BigDecimal.ZERO else price - previousClose)
            return ResolvedQuote(result, QuoteOrigin(result.price, source, quote.date, time, quote.isTrial))
        }
        quote.lastPrice?.let {
            val source = if (quote.lastPriceSource == LastTradeSource.CURRENT) QuoteSource.TRADE else QuoteSource.LAST_TRADE
            return traded(it, source, quote.lastPriceTime)
        }
        quote.midPrice?.let { return traded(it, QuoteSource.MID, quote.lastPriceTime) }
        lastTrade?.let { return traded(it, QuoteSource.LAST_TRADE, lastTradeTime) }
        if (cached != null && cached.price > 0.0) {
            // 上一輪寫進快取的昨收，標示仍是昨收
            val origin = if (cached.price == previousClose?.toDouble()) {
                QuoteOrigin(cached.price, QuoteSource.PREVIOUS_CLOSE, quote.date, quote.lastPriceTime, quote.isTrial)
            } else {
                QuoteOrigin(cached.price, QuoteSource.KEPT, isTrial = quote.isTrial)
            }
            return ResolvedQuote(cached, origin)
        }
        return previousClose?.let { traded(it, QuoteSource.PREVIOUS_CLOSE, quote.lastPriceTime) }
    }

    /** 除權息當天不比價（change 是 null），漲跌顯示 0 */
    fun fromClose(close: DailyClose): PriceQuote? = close.close?.let { of(it, close.change ?: BigDecimal.ZERO) }

    private fun of(price: BigDecimal, change: BigDecimal): PriceQuote {
        val base = (price - change).toDouble()
        return PriceQuote(
            price = price.toDouble(),
            change = change.toDouble(),
            changePercent = if (base > 0.0) change.toDouble() / base * 100 else 0.0
        )
    }
}
