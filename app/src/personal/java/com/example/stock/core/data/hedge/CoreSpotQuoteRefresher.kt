package com.example.stock.core.data.hedge

import com.example.stock.core.domain.quote.StockQuote
import com.example.stock.core.domain.repository.StockRepository
import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.SpotQuoteRefresher
import com.example.stock.core.domain.quote.RefreshQuotesUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.datetime.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 卡 A4：先用核心的 RefreshQuotesUseCase 一次批次抓完台股（抓到的由它寫回快取）。
 * 批次沒抓到的（美股、查不到的、批次失敗時全部）才照雜項 9 的做法逐檔抓：
 * `StockRepository.fetchStockDetail()` 抓價、`TransactionRepository.savePriceCache()` 寫回快取。
 * 都是核心的公開方法。
 *
 * 只把抓到的代號寫回快取（savePriceCache 是逐筆 upsert），抓不到的代號維持原本的快取，不會被覆蓋成 0。
 * 上次更新時間只放在記憶體：hedge.db 不升版、DataStore 又不在備份內，重開 App 後顯示「尚未更新」。
 */
@Singleton
class CoreSpotQuoteRefresher @Inject constructor(
    private val stockRepository: StockRepository,
    private val transactionRepository: TransactionRepository,
    private val clock: HedgeClock,
    private val refreshQuotes: RefreshQuotesUseCase
) : SpotQuoteRefresher {

    private val _lastRefreshedAt = MutableStateFlow<Instant?>(null)
    override val lastRefreshedAt: Flow<Instant?> = _lastRefreshedAt.asStateFlow()

    override suspend fun refresh(symbols: Collection<String>): Set<String> {
        val fetched = mutableMapOf<String, StockQuote>()
        val failed = mutableSetOf<String>()
        val batched = fetchBatch(symbols)

        try {
            (symbols - batched).forEachIndexed { index, symbol ->
                // 和首頁的 updateAllPrices 一樣，每筆之間間隔一下，避免被報價來源擋
                if (index > 0) delay(REQUEST_INTERVAL_MS)
                val detail = try {
                    stockRepository.fetchStockDetail(symbol)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                if (detail != null && detail.currentPrice > 0.0) {
                    fetched[symbol] = StockQuote(detail.currentPrice, detail.change, detail.changePercent)
                } else {
                    failed += symbol
                }
            }
        } finally {
            // 中途被取消（例如離開週檢視頁）時，已經抓到的報價也要寫回，不要白抓
            if (fetched.isNotEmpty()) {
                withContext(NonCancellable) { transactionRepository.savePriceCache(fetched) }
            }
        }

        _lastRefreshedAt.value = clock.now()
        return failed
    }

    /** 批次抓到的代號；失敗時是空的，全部交給逐檔 */
    private suspend fun fetchBatch(symbols: Collection<String>): Set<String> = try {
        refreshQuotes(symbols, useFallback = false).quotes.keys
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        emptySet()
    }

    private companion object {
        const val REQUEST_INTERVAL_MS = 500L
    }
}
