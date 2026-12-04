package com.example.stock.core.domain.quote

import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * 更新報價（卡 A4）：台股一次批次抓，抓不到的台股與美股、加密貨幣逐檔走備援（Yahoo）。
 * 只寫回這次抓到、而且有變的代號；抓不到的維持原值，不會被覆蓋成 0。
 */
class RefreshQuotesUseCase @Inject constructor(
    private val twQuotes: TwQuoteRepository,
    private val fallback: FallbackQuoteSource,
    private val store: QuoteStore,
    private val originStore: QuoteOriginStore
) {
    /** @param useFallback false 時只做台股批次（輪詢用，避免每 10 秒打一次 Yahoo） */
    suspend operator fun invoke(symbols: Collection<String>, useFallback: Boolean = true): RefreshQuotesResult {
        val wanted = symbols.filter { it.isNotBlank() }.distinct()
        val cached = store.load()
        // 存的代號 → 台股代號；0050 與 0050.TW 都查 0050
        val tw = wanted.mapNotNull { symbol -> TwSymbol.code(symbol)?.let { symbol to it } }.toMap()

        val batch = if (tw.isEmpty()) TwQuotes(emptyMap(), null) else fetchBatch(tw, cached)
        val fetched = tw.mapNotNull { (symbol, code) ->
            batch.quotes[code]?.takeIf { it.price > 0.0 }?.let { symbol to it }
        }.toMap().toMutableMap()
        // 批次的結果先寫，畫面不用等逐檔的備援
        saveChanged(fetched, cached)
        originStore.put(fetched.keys.mapNotNull { symbol -> batch.origins[tw.getValue(symbol)]?.let { symbol to it } }.toMap())

        if (useFallback) {
            wanted.filter { it !in fetched }.forEachIndexed { index, symbol ->
                if (index > 0) delay(FALLBACK_INTERVAL_MS)
                val quote = fetchFallback(symbol) ?: return@forEachIndexed
                fetched[symbol] = quote
                // 逐檔寫，中途被取消也不會白抓
                saveChanged(mapOf(symbol to quote), cached)
                originStore.put(mapOf(symbol to QuoteOrigin(quote.price, QuoteSource.FALLBACK)))
            }
        }
        return RefreshQuotesResult(fetched, wanted.toSet() - fetched.keys, batch.misDate)
    }

    /** 快取用存的代號，查詢用台股代號 */
    private suspend fun fetchBatch(tw: Map<String, String>, cached: Map<String, PriceQuote>): TwQuotes = try {
        val cachedByCode = mutableMapOf<String, PriceQuote>()
        tw.forEach { (symbol, code) -> cached[symbol]?.let { cachedByCode.putIfAbsent(code, it) } }
        twQuotes.fetch(tw.values.distinct(), cachedByCode)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        TwQuotes(emptyMap(), null)
    }

    private suspend fun fetchFallback(symbol: String): PriceQuote? = try {
        fallback.fetch(symbol)?.takeIf { it.price > 0.0 }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private suspend fun saveChanged(quotes: Map<String, PriceQuote>, cached: Map<String, PriceQuote>) {
        val changed = quotes.filter { (symbol, quote) -> cached[symbol] != quote }
        if (changed.isNotEmpty()) store.save(changed)
    }

    private companion object {
        const val FALLBACK_INTERVAL_MS = 500L
    }
}
