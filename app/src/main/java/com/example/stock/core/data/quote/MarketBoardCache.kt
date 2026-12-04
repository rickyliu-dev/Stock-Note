package com.example.stock.core.data.quote

import com.example.stock.core.domain.market.MarketBoard
import com.example.stock.core.domain.market.MarketDataRemoteDataSource
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant

/**
 * 代號 → 上市／上櫃，來源是後端的 symbols.json，記憶體快取一天。
 * 抓不到時沿用舊的（沒有就是空的，由 MIS 兩種前綴都試），5 分鐘後才再試，免得後端掛掉時每次輪詢都去等它。
 */
@Singleton
class MarketBoardCache @Inject constructor(
    private val remote: MarketDataRemoteDataSource,
    private val clock: Clock
) {
    private val mutex = Mutex()
    private var boards: Map<String, MarketBoard> = emptyMap()
    private var nextLoadAt: Instant? = null

    suspend fun boards(): Map<String, MarketBoard> = mutex.withLock {
        val now = clock.now()
        val due = nextLoadAt
        if (due == null || now >= due) {
            val loaded = try {
                remote.symbols()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (loaded != null) boards = loaded.mapValues { it.value.board }
            nextLoadAt = now + if (loaded != null) 1.days else 5.minutes
        }
        boards
    }
}
