package com.example.stock.core.data.market

import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.domain.market.DailyClose
import com.example.stock.core.domain.market.DailyCloseTable
import com.example.stock.core.domain.market.MarketDataFormatException
import com.example.stock.core.domain.market.MarketDataRemoteDataSource
import com.example.stock.core.domain.market.MarketDataRepository
import com.example.stock.core.domain.market.MarketPriceConverter
import java.math.BigDecimal
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.LocalDate

@Singleton
class MarketDataRepositoryImpl @Inject constructor(
    private val remote: MarketDataRemoteDataSource,
    private val dao: DailyCloseDao,
    private val transactionRepository: TransactionRepository
) : MarketDataRepository {

    /** 同時要求同一天時，後到的等前一個寫完再讀快取，不重複下載 */
    private val fetchMutex = Mutex()

    override suspend fun latestCloseDate(): LocalDate? = remote.meta()?.datasets?.get("close")

    override suspend fun tradingDays(year: Int): List<LocalDate>? = remote.tradingDays(year)

    override suspend fun closes(date: LocalDate, symbols: Collection<String>): Map<String, DailyClose>? {
        val wanted = symbols.toSet()
        if (wanted.isEmpty()) return emptyMap()
        fromCache(date, wanted)?.let { return it }
        return fetchMutex.withLock {
            fromCache(date, wanted) ?: fetch(date, wanted)
        }
    }

    override suspend fun close(date: LocalDate, symbol: String): DailyClose? = closes(date, listOf(symbol))?.get(symbol)

    override suspend fun closeOnOrBefore(date: LocalDate, symbol: String): DailyClose? {
        // 停牌期間代號不在收盤檔裡（0050 在 2025-06-11～06-17，實測 06-12、06-17），要一天一天往前找
        return tradingDaysOnOrBefore(date).firstNotNullOfOrNull { close(it, symbol) }
    }

    override suspend fun missingSymbols(date: LocalDate, symbols: Collection<String>): Set<String> =
        symbols.toSet() - dao.findAllOn(date.toString()).map { it.symbol }.toSet()

    /** 有任何一個代號沒查過就回傳 null */
    private suspend fun fromCache(date: LocalDate, wanted: Set<String>): Map<String, DailyClose>? {
        val rows = dao.findAllOn(date.toString()).associateBy { it.symbol }
        return if (rows.keys.containsAll(wanted)) toCloses(rows.filterKeys { it in wanted }.values) else null
    }

    private suspend fun fetch(date: LocalDate, wanted: Set<String>): Map<String, DailyClose>? {
        // 只有 meta 有 schema 版本，先讀它，版本不符時 meta() 會丟例外
        remote.meta() ?: throw MarketDataFormatException("市場資料沒有 meta，無法確認版本")
        // 404 不寫入：可能只是當天的檔案還沒產生
        val table = remote.close(date) ?: return null
        if (table.date != date) throw MarketDataFormatException("市場資料日期不符：要 $date，拿到 ${table.date}")

        val held = transactionRepository.transactionsDesc.first().map { it.symbol }.filter { it.isNotBlank() }
        val rows = (wanted + held).map { toEntity(table, it) }
        dao.upsertAll(rows)
        return toCloses(rows.filter { it.symbol in wanted })
    }

    private suspend fun tradingDaysOnOrBefore(date: LocalDate): List<LocalDate> {
        fun latest(days: List<LocalDate>) = days.filter { it <= date }.sortedDescending().take(MAX_LOOKBACK_DAYS)
        val thisYear = latest(remote.tradingDays(date.year).orEmpty())
        if (thisYear.size == MAX_LOOKBACK_DAYS) return thisYear
        return latest(thisYear + remote.tradingDays(date.year - 1).orEmpty())
    }

    /** 代號不在收盤檔裡時存一列 null，代表這天查過了 */
    private fun toEntity(table: DailyCloseTable, symbol: String): DailyCloseEntity {
        val quote = table.quotes[symbol]
        return DailyCloseEntity(
            date = table.date.toString(),
            symbol = symbol,
            openTimes100 = quote?.open?.let(MarketPriceConverter::toTimes100),
            highTimes100 = quote?.high?.let(MarketPriceConverter::toTimes100),
            lowTimes100 = quote?.low?.let(MarketPriceConverter::toTimes100),
            closeTimes100 = quote?.close?.let(MarketPriceConverter::toTimes100),
            changeTimes100 = quote?.change?.let(MarketPriceConverter::toTimes100),
            volume = quote?.volume ?: 0L,
            stale = quote?.stale ?: false
        )
    }

    private fun toCloses(rows: Collection<DailyCloseEntity>): Map<String, DailyClose> =
        rows.filter { it.closeTimes100 != null }.associate { it.symbol to toDailyClose(it) }

    private fun toDailyClose(row: DailyCloseEntity) = DailyClose(
        open = row.openTimes100?.let(::price),
        high = row.highTimes100?.let(::price),
        low = row.lowTimes100?.let(::price),
        close = row.closeTimes100?.let(::price),
        change = row.changeTimes100?.let(::price),
        volume = row.volume,
        stale = row.stale
    )

    private fun price(times100: Long): BigDecimal = BigDecimal.valueOf(times100, 2)

    private companion object {
        const val MAX_LOOKBACK_DAYS = 10
    }
}
