package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.ExpiredPositionDetector
import com.example.stock.core.domain.hedge.calc.ManualPriceExpiry
import com.example.stock.core.domain.hedge.calc.SettlementDateCalculator
import com.example.stock.core.domain.hedge.calc.TaifexDailyReportParser
import com.example.stock.core.domain.hedge.repository.FuturesManualPriceRepository
import com.example.stock.core.domain.hedge.model.FuturesQuote
import com.example.stock.core.domain.hedge.model.FuturesQuoteRefreshResult
import com.example.stock.core.domain.hedge.model.TaifexDailyQuote
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import com.example.stock.core.domain.hedge.repository.FuturesPositionRepository
import com.example.stock.core.domain.hedge.repository.FuturesQuoteFetcher
import com.example.stock.core.domain.hedge.repository.FuturesQuoteRepository
import com.example.stock.core.domain.hedge.repository.HedgeClock
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlin.time.Duration.Companion.hours

/**
 * 從期交所日行情更新期貨價格（卡 3-6）。只抓有未平倉部位的「契約＋月份」，不抓選擇權；
 * 已過預估結算日的月份不抓，另外列在 expired（雜項 21）。
 * 有送請求時，順便存下每個契約的近月價格（雜項 23，組合建議用），列在 nearMonth。
 * 由 RefreshFuturesDataUseCase 執行：週檢視頁按鈕、打開週檢視頁、首頁「更新」（雜項 24）；不背景排程。抓不到的不覆蓋舊價格。
 * 每個要抓的契約月份在 1 小時內都已經抓過時不送請求（2026-11-21 決定，避免頻繁存取期交所）。
 */
class RefreshFuturesQuotesUseCase @Inject constructor(
    private val positionRepository: FuturesPositionRepository,
    private val specRepository: FuturesContractSpecRepository,
    private val fetcher: FuturesQuoteFetcher,
    private val quoteRepository: FuturesQuoteRepository,
    private val clock: HedgeClock,
    private val manualPriceRepository: FuturesManualPriceRepository
) {

    suspend operator fun invoke(): FuturesQuoteRefreshResult {
        val openTargets = positionRepository.observeAll().first()
            .filter { it.isOpen }
            .map { it.contractCode to it.contractMonth }
            .distinct()
            .sortedWith(compareBy({ it.first }, { it.second }))
        // 雜項 21：已過預估結算日的月份，期交所日行情已經沒有，不送請求、不列為抓不到
        val today = clock.today()
        val (expiredTargets, targets) = openTargets.partition { ExpiredPositionDetector.isExpiredMonth(it.second, today) }
        val expired = expiredTargets.map { label(it) }
        if (targets.isEmpty()) return FuturesQuoteRefreshResult(emptyList(), emptyList(), expired = expired)

        val now = clock.now()
        val existing = quoteRepository.observeAll().first()
        val fetchedAtByKey = existing.associate { (it.contractCode to it.contractMonth) to it.fetchedAt }
        // 雜項 24 第二段：MIS 已經寫了比日行情新的交易日價格時，日行情（約落後一個交易日）不要蓋掉它
        val existingDateByKey = existing.associate { (it.contractCode to it.contractMonth) to it.tradingDate }
        val allFresh = targets.all { target ->
            val fetchedAt = fetchedAtByKey[target] ?: return@all false
            now - fetchedAt < MIN_INTERVAL
        }
        if (allFresh) return FuturesQuoteRefreshResult(emptyList(), emptyList(), skippedAsFresh = true, expired = expired)

        val quoteCodeByContract = specRepository.observeAll().first()
            .associate { it.code to it.quoteCode?.takeIf { code -> code.isNotBlank() } }

        val report = try {
            TaifexDailyReportParser.parse(fetcher.fetchDailyReport())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return FuturesQuoteRefreshResult(
                updated = emptyList(),
                failed = targets.map { label(it) },
                error = "抓不到期交所資料：${e.message ?: e.javaClass.simpleName}",
                expired = expired
            )
        }
        val reportByKey = report.associateBy { it.quoteCode to it.contractMonth }

        val found = mutableListOf<FuturesQuote>()
        val failed = mutableListOf<String>()
        for (target in targets) {
            val (contractCode, month) = target
            val quoteCode = quoteCodeByContract[contractCode]
            val quote = quoteCode?.let { reportByKey[it to month] }
            if (quote == null) {
                failed += label(target)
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
        // 雜項 23：順便存下每個契約的近月價格（手上沒有這個契約時，組合建議用它）；不另外送請求
        val nearMonth = nearMonthQuotes(report, quoteCodeByContract, today, now)
            .filter { near -> found.none { it.contractCode == near.contractCode && it.contractMonth == near.contractMonth } }
        val toSave = (found + nearMonth).filter { quote ->
            val existingDate = existingDateByKey[quote.contractCode to quote.contractMonth]
            existingDate == null || existingDate <= quote.tradingDate
        }
        if (toSave.isNotEmpty()) quoteRepository.saveAll(toSave)
        return FuturesQuoteRefreshResult(
            updated = found.map { "${it.contractCode} ${it.contractMonth}" },
            nearMonth = nearMonth.map { "${it.contractCode} ${it.contractMonth}" },
            failed = failed,
            clearedManual = clearSupersededManualPrices(found),
            expired = expired
        )
    }

    /**
     * 每個有期交所代碼的契約，取近月 = 預估結算日還沒過、最快結算的月份（只看 yyyyMM 的月契約，不看週契約）。
     */
    private fun nearMonthQuotes(
        report: List<TaifexDailyQuote>,
        quoteCodeByContract: Map<String, String?>,
        today: LocalDate,
        now: Instant
    ): List<FuturesQuote> = quoteCodeByContract.mapNotNull { (contractCode, quoteCode) ->
        if (quoteCode == null) return@mapNotNull null
        val near = report
            .filter { it.quoteCode == quoteCode && SettlementDateCalculator.isValidContractMonth(it.contractMonth) }
            .filter { !ExpiredPositionDetector.isExpiredMonth(it.contractMonth, today) }
            .minByOrNull { it.contractMonth }
            ?: return@mapNotNull null
        FuturesQuote(
            contractCode = contractCode,
            contractMonth = near.contractMonth,
            priceTimes100 = near.priceTimes100,
            isSettlement = near.isSettlement,
            tradingDate = near.tradingDate,
            fetchedAt = now
        )
    }.sortedBy { it.contractCode }

    /** 手動現價在這次抓到的價格產生（該交易日 13:45）之前輸入的，清除，改用期交所價格 */
    private suspend fun clearSupersededManualPrices(found: List<FuturesQuote>): List<String> {
        val quoteByKey = found.associateBy { it.contractCode to it.contractMonth }
        val superseded = manualPriceRepository.observeAll().first().filter { manual ->
            val quote = quoteByKey[manual.contractCode to manual.contractMonth] ?: return@filter false
            ManualPriceExpiry.isSuperseded(manual.updatedAt, quote.tradingDate)
        }
        superseded.forEach { manualPriceRepository.delete(it.contractCode, it.contractMonth) }
        return superseded.map { "${it.contractCode} ${it.contractMonth}" }
    }

    private fun label(target: Pair<String, String>) = "${target.first} ${target.second}"

    private companion object {
        /** 同一個契約月份 1 小時內不重抓 */
        val MIN_INTERVAL = 1.hours
    }
}
