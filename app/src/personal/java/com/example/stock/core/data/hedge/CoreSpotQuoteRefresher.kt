package com.example.stock.core.data.hedge

import com.example.stock.core.data.dataClass.StockQuote
import com.example.stock.core.data.repository.StockRepository
import com.example.stock.core.data.repository.TransactionRepository
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.SpotQuoteRefresher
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
 * 用核心既有的方法更新報價：`StockRepository.fetchStockDetail()` 抓價、`TransactionRepository.savePriceCache()` 寫回快取。
 * 兩個都是核心原本就有的公開方法，不需要修改 src/main。
 *
 * 只把抓到的代號寫回快取（savePriceCache 是逐筆 upsert），抓不到的代號維持原本的快取，不會被覆蓋成 0。
 * 上次更新時間只放在記憶體：hedge.db 不升版、DataStore 又不在備份內，重開 App 後顯示「尚未更新」。
 */
@Singleton
class CoreSpotQuoteRefresher @Inject constructor(
    private val stockRepository: StockRepository,
    private val transactionRepository: TransactionRepository,
    private val clock: HedgeClock
) : SpotQuoteRefresher {

    private val _lastRefreshedAt = MutableStateFlow<Instant?>(null)
    override val lastRefreshedAt: Flow<Instant?> = _lastRefreshedAt.asStateFlow()

    override suspend fun refresh(symbols: Collection<String>): Set<String> {
        val fetched = mutableMapOf<String, StockQuote>()
        val failed = mutableSetOf<String>()

        try {
            symbols.forEachIndexed { index, symbol ->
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

    private companion object {
        const val REQUEST_INTERVAL_MS = 500L
    }
}
