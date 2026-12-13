package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.ExpiredPositionDetector
import com.example.stock.core.domain.hedge.calc.FuturesTradingSession
import com.example.stock.core.domain.hedge.calc.ManualPriceExpiry
import com.example.stock.core.domain.hedge.calc.TaifexMisCodes
import com.example.stock.core.domain.hedge.calc.TaifexMisParser
import com.example.stock.core.domain.hedge.model.FuturesIntradayRefreshResult
import com.example.stock.core.domain.hedge.model.FuturesQuote
import com.example.stock.core.domain.hedge.model.TaifexMisQuote
import com.example.stock.core.domain.hedge.model.TaifexMisSession
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import com.example.stock.core.domain.hedge.repository.FuturesManualPriceRepository
import com.example.stock.core.domain.hedge.repository.FuturesMisFetcher
import com.example.stock.core.domain.hedge.repository.FuturesPositionRepository
import com.example.stock.core.domain.hedge.repository.FuturesQuoteRepository
import com.example.stock.core.domain.hedge.repository.HedgeClock
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * 從期交所 MIS 抓期貨盤中／夜盤價格（雜項 24 第二段）。
 *
 * - 對象：契約設定裡 MIS 有對照的契約（大台、小台、微台；SRF 用 NYF 代替，見 TaifexMisCodes）。
 * - 每個契約抓日盤與夜盤兩次。日盤交易時間內，同一個月份取時間最新的；
 *   日盤以外（收盤後、夜盤、週末）一律用日盤那一筆（收盤後就是結算價），和券商算損益的方式相同，
 *   日盤沒有這個月份時才用夜盤（雜項 28）。日盤收盤後的結算價時間算 13:45。
 * - 寫入有未平倉部位的月份（已過結算日的不寫）＋近月（組合建議用）。存在 futures_quote，不改資料庫。
 * - 抓到結算價時，比它舊的手動現價照卡 3-6 規則清除；盤中、夜盤的成交價不清除手動現價（手動優先到收盤）。
 * - 不節流：輪詢的間隔由呼叫端控制。
 */
class RefreshFuturesIntradayUseCase @Inject constructor(
    private val positionRepository: FuturesPositionRepository,
    private val specRepository: FuturesContractSpecRepository,
    private val fetcher: FuturesMisFetcher,
    private val quoteRepository: FuturesQuoteRepository,
    private val clock: HedgeClock,
    private val manualPriceRepository: FuturesManualPriceRepository
) {

    suspend operator fun invoke(): FuturesIntradayRefreshResult {
        val today = clock.today()
        val now = clock.now()
        val openMonthsByContract = positionRepository.observeAll().first()
            .filter { it.isOpen && !ExpiredPositionDetector.isExpiredMonth(it.contractMonth, today) }
            .groupBy({ it.contractCode }, { it.contractMonth })
        val targets = specRepository.observeAll().first().mapNotNull { spec ->
            val quoteCode = spec.quoteCode?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val product = TaifexMisCodes.productFor(quoteCode) ?: return@mapNotNull null
            Triple(spec.code, product, quoteCode)
        }
        if (targets.isEmpty()) return FuturesIntradayRefreshResult()

        val daySession = FuturesTradingSession.isDaySession(now.toLocalDateTime(TAIPEI))
        val found = mutableListOf<FuturesQuote>()
        val failed = mutableListOf<String>()
        val errors = mutableListOf<String>()
        for ((contractCode, product, _) in targets) {
            val quotesBySession = TaifexMisSession.entries.associateWith { session ->
                try {
                    TaifexMisParser.parse(fetcher.fetchQuoteList(product, session), product.cid, session, today)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    errors += e.message ?: e.javaClass.simpleName
                    emptyList()
                }
            }
            val latestByMonth: Map<String, TaifexMisQuote> = pickByMonth(quotesBySession, daySession)
            if (latestByMonth.isEmpty()) {
                failed += contractCode
                continue
            }
            val nearMonth = latestByMonth.keys
                .filter { !ExpiredPositionDetector.isExpiredMonth(it, today) }
                .minOrNull()
            val wanted = (openMonthsByContract[contractCode].orEmpty() + listOfNotNull(nearMonth)).distinct().sorted()
            for (month in wanted) {
                val quote = latestByMonth[month]
                if (quote == null) {
                    failed += "$contractCode $month"
                } else {
                    found += FuturesQuote(
                        contractCode = contractCode,
                        contractMonth = month,
                        priceTimes100 = quote.priceTimes100,
                        isSettlement = quote.isSettlement,
                        tradingDate = quote.tradingDate,
                        fetchedAt = now
                    )
                }
            }
        }
        if (found.isNotEmpty()) {
            quoteRepository.saveAll(found)
            clearManualPricesSupersededBySettlement(found)
        }
        return FuturesIntradayRefreshResult(
            updated = found.map { "${it.contractCode} ${it.contractMonth}" },
            failed = failed,
            error = if (found.isEmpty() && errors.isNotEmpty()) "抓不到期交所即時行情：${errors.first()}" else null
        )
    }

    /**
     * 每個月份要用哪一筆：日盤交易時間內取時間最新的；其他時間優先用日盤那一筆，日盤沒有這個月份才用夜盤。
     */
    private fun pickByMonth(
        quotesBySession: Map<TaifexMisSession, List<TaifexMisQuote>>,
        daySession: Boolean
    ): Map<String, TaifexMisQuote> {
        val latest = quotesBySession.values.flatten()
            .groupBy { it.contractMonth }
            .mapValues { (_, list) -> list.maxBy { it.quoteTime } }
        if (daySession) return latest
        val day = quotesBySession[TaifexMisSession.DAY].orEmpty()
            .groupBy { it.contractMonth }
            .mapValues { (_, list) -> list.maxBy { it.quoteTime } }
        return latest + day
    }

    private suspend fun clearManualPricesSupersededBySettlement(found: List<FuturesQuote>) {
        val settlementByKey = found.filter { it.isSettlement }.associateBy { it.contractCode to it.contractMonth }
        if (settlementByKey.isEmpty()) return
        manualPriceRepository.observeAll().first()
            .filter { manual ->
                val quote = settlementByKey[manual.contractCode to manual.contractMonth] ?: return@filter false
                ManualPriceExpiry.isSuperseded(manual.updatedAt, quote.tradingDate)
            }
            .forEach { manualPriceRepository.delete(it.contractCode, it.contractMonth) }
    }

    private companion object {
        val TAIPEI = TimeZone.of("Asia/Taipei")
    }
}
