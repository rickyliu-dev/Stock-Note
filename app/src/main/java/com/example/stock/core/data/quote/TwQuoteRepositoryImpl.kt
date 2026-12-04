package com.example.stock.core.data.quote

import com.example.stock.core.domain.market.DailyClose
import com.example.stock.core.domain.market.MarketDataRepository
import com.example.stock.core.domain.quote.LastTrade
import com.example.stock.core.domain.quote.LastTradeStore
import com.example.stock.core.domain.quote.MisQuote
import com.example.stock.core.domain.quote.MisQuoteSource
import com.example.stock.core.domain.quote.PriceQuote
import com.example.stock.core.domain.quote.ResolvedQuote
import com.example.stock.core.domain.quote.TwQuoteRepository
import com.example.stock.core.domain.quote.TwQuoteResolver
import com.example.stock.core.domain.quote.TwQuotes
import com.example.stock.core.domain.quote.TwTradingSession
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CancellationException
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime

/**
 * 來源順序：
 * - 盤中：MIS。MIS 失敗時不用收盤資料（會倒退成前一交易日），交給備援。
 * - 盤後、假日：後端最新收盤；MIS 的日期比較新時用 MIS（13:35 到後端產生當天檔案之間）。
 */
@Singleton
class TwQuoteRepositoryImpl @Inject constructor(
    private val mis: MisQuoteSource,
    private val marketData: MarketDataRepository,
    private val clock: Clock,
    private val lastTradeStore: LastTradeStore
) : TwQuoteRepository {

    /** 代號 → 最後一次成交價：這一刻沒有成交時沿用。重開 App 後從 [lastTradeStore] 讀回 */
    private val lastTrades = ConcurrentHashMap<String, LastTrade>()

    /** 已經從 [lastTradeStore] 讀過的代號 */
    private val loaded = ConcurrentHashMap.newKeySet<String>()

    /** 代號 → 採用過最新的一筆 MIS 報價：較舊的回應可能晚到 */
    private val accepted = ConcurrentHashMap<String, MisQuote>()

    @Volatile
    private var latestClose: Pair<Instant, LocalDate>? = null

    override suspend fun fetch(symbols: Collection<String>, cached: Map<String, PriceQuote>): TwQuotes {
        val now = clock.now().toLocalDateTime(TwTradingSession.ZONE)
        val today = now.date
        val isOpen = TwTradingSession.isOpen(now)

        // 盤中不先問後端：10 秒一次的輪詢只打 MIS
        val latestBefore = if (isOpen) null else latestCloseDate()
        val misQuotes = if (isOpen || latestBefore != today) fetchMis(symbols) else emptyMap()
        val misDate = misQuotes?.values?.maxOfOrNull { it.date }

        // 平日開盤後 MIS 失敗、今天的收盤又還沒產生：收盤資料是舊的，寧可用備援
        if (misQuotes == null && TwTradingSession.hasStartedToday(now) && latestBefore != today) {
            return TwQuotes(emptyMap(), null)
        }
        // 開盤前 MIS 可能已經換成今天的日期，但還沒有真正的成交（試撮），不採用
        val usable = misQuotes.orEmpty().filterValues {
            it.date < today || TwTradingSession.hasStartedToday(now)
        }

        val result = mutableMapOf<String, ResolvedQuote>()
        val remaining = symbols.filter { symbol ->
            val quote = usable[symbol]?.takeIf { isOpen && it.date == today }?.let { fromMis(it, cached) }
            if (quote != null) result[symbol] = quote
            quote == null
        }
        if (remaining.isEmpty()) return toQuotes(result, misDate)

        val latest = latestBefore ?: latestCloseDate()
        val closes = if (latest == null) emptyMap() else closesOn(latest, remaining)
        remaining.forEach { symbol ->
            val misQuote = usable[symbol]
            val fromMis = misQuote?.let { fromMis(it, cached) }
            val fromClose = latest?.let { date -> closes[symbol]?.let { TwQuoteResolver.resolveClose(it, date) } }
            val misIsNewer = misQuote != null && (latest == null || misQuote.date > latest)
            val quote = if (misIsNewer) fromMis ?: fromClose else fromClose ?: fromMis
            if (quote != null) result[symbol] = quote
        }
        return toQuotes(result, misDate)
    }

    private fun toQuotes(resolved: Map<String, ResolvedQuote>, misDate: LocalDate?) =
        TwQuotes(resolved.mapValues { it.value.quote }, misDate, resolved.mapValues { it.value.origin })

    /** 失敗回傳 null */
    private suspend fun fetchMis(symbols: Collection<String>): Map<String, MisQuote>? {
        loadLastTrades(symbols)
        val quotes = attempt { mis.fetch(symbols) }?.mapValues { (_, quote) -> newest(quote) } ?: return null
        val changed = quotes.filterValues(::remember).keys.mapNotNull { symbol -> lastTrades[symbol]?.let { symbol to it } }
        // 寫入失敗不影響這次的報價
        if (changed.isNotEmpty()) attempt { lastTradeStore.save(changed.toMap()) }
        return quotes
    }

    /** 讀取失敗時不標記成讀過，下次再試 */
    private suspend fun loadLastTrades(symbols: Collection<String>) {
        val missing = symbols.filter { it !in loaded }
        if (missing.isEmpty()) return
        val trades = attempt { lastTradeStore.load(missing) } ?: return
        trades.forEach { (symbol, trade) -> lastTrades.putIfAbsent(symbol, trade) }
        loaded += missing
    }

    /** 比採用過的舊就丟棄，改用採用過的那一筆；剛重開 App 時和持久化的成交價比，舊的只留昨收 */
    private fun newest(quote: MisQuote): MisQuote {
        val isLate = lastTrades[quote.symbol]?.let { quote.isOlderThan(it) } == true
        val usable = if (isLate) quote.withoutPrices() else quote
        return accepted.merge(quote.symbol, usable) { old, new -> if (new.isOlderThan(old)) old else new } ?: usable
    }

    /** 記下成交價，有變才回傳 true */
    private fun remember(quote: MisQuote): Boolean {
        val trade = quote.lastTrade ?: return false
        var isChanged = false
        lastTrades.compute(quote.symbol) { _, old ->
            if (old != null && quote.isOlderThan(old)) return@compute old
            isChanged = trade != old
            trade
        }
        return isChanged
    }

    private fun fromMis(quote: MisQuote, cached: Map<String, PriceQuote>): ResolvedQuote? {
        val lastTrade = lastTrades[quote.symbol]?.takeIf { it.date == quote.date }
        return TwQuoteResolver.resolveMis(quote, lastTrade, cached[quote.symbol])
    }

    private suspend fun closesOn(date: LocalDate, symbols: List<String>): Map<String, DailyClose> =
        attempt { marketData.closes(date, symbols) }.orEmpty()

    /** 記 5 分鐘：盤中有查不到的代號時，不要每次輪詢都讀 meta */
    private suspend fun latestCloseDate(): LocalDate? {
        val now = clock.now()
        latestClose?.let { (loadedAt, date) -> if (now - loadedAt < CLOSE_DATE_TTL) return date }
        return attempt { marketData.latestCloseDate() }?.also { latestClose = now to it }
    }

    /** 失敗回傳 null；取消照常往外丟 */
    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private companion object {
        val CLOSE_DATE_TTL = 5.minutes
    }
}
