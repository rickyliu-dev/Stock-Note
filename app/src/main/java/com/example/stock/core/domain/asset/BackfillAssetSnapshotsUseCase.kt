package com.example.stock.core.domain.asset

import com.example.stock.core.domain.repository.AssetHistoryRepository
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.domain.market.MarketDataRepository
import com.example.stock.core.domain.quote.TwSymbol
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate
import javax.inject.Inject

/**
 * 用後端歷史收盤補齊資產走勢缺少的交易日（卡 A3）。
 * - 已經有的快照不覆蓋（包括首頁用即時報價寫的今天）
 * - 每個日期依從舊到新補；網路或格式錯誤直接丟出，已寫入的點保留，下次接著補
 * - 收盤檔同一天只下載一次（`MarketDataRepository` 會快取所有帳戶持有過的代號）
 */
class BackfillAssetSnapshotsUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val marketDataRepository: MarketDataRepository,
    private val assetHistoryRepository: AssetHistoryRepository,
    private val settingsRepository: SettingsRepository,
    private val calculator: AssetSnapshotCalculator
) {

    companion object {
        /** 每天定期工作每個帳戶最多補幾天 */
        const val DAILY_LIMIT = 60

        /** 停牌時往前找幾個交易日（與 MarketDataRepository.closeOnOrBefore 相同） */
        private const val MAX_LOOKBACK_DAYS = 10
    }

    /**
     * @param accountId 只補這個帳戶；null 代表所有帳戶
     * @param limitPerAccount 每個帳戶最多補幾天；null 代表不設上限（清除走勢後立即補回）
     * @param onProgress 每補完一天呼叫一次（已完成, 總數）
     * @return 實際寫入的天數
     */
    suspend operator fun invoke(
        accountId: Long? = null,
        limitPerAccount: Int? = DAILY_LIMIT,
        onProgress: suspend (done: Int, total: Int) -> Unit = { _, _ -> }
    ): Int {
        val lastDate = marketDataRepository.latestCloseDate() ?: return 0
        val accounts = transactionRepository.allAccounts.first()
            .filter { accountId == null || it.id == accountId }
        val settings = settingsRepository.twSettingsFlow.first()
        val method = settingsRepository.costBasisMethodFlow.first()
        val includeDividends = settingsRepository.includeDividendsFlow.first()

        // 先排好所有帳戶要補的日期，才能顯示總進度
        val tradingDaysByYear = mutableMapOf<Int, List<LocalDate>>()
        val tradingDays: suspend (Int) -> List<LocalDate> = { year ->
            tradingDaysByYear[year] ?: (
                marketDataRepository.tradingDays(year)
                    ?: if (LocalDate(year, 12, 31) < MissingSnapshotDates.FIRST_MARKET_DATE) MissingSnapshotDates.weekdays(year)
                    else emptyList()
                ).also { tradingDaysByYear[year] = it }
        }

        val plans = accounts.mapNotNull { account ->
            val transactions = transactionRepository.transactionsByAccount(account.id).first()
            val firstDate = transactions.minOfOrNull { it.date } ?: return@mapNotNull null
            if (firstDate > lastDate) return@mapNotNull null
            val days = (firstDate.year..lastDate.year).flatMap { tradingDays(it) }
            val dates = MissingSnapshotDates.find(
                tradingDays = days,
                from = firstDate,
                to = lastDate,
                existing = assetHistoryRepository.existingDates(account.id),
                limit = limitPerAccount
            )
            if (dates.isEmpty()) null else Triple(account, transactions, dates)
        }

        val total = plans.sumOf { it.third.size }
        var done = 0
        var written = 0
        // 依日期從舊到新、跨帳戶交錯處理，同一天的收盤檔只下載一次
        val work = plans.flatMap { (account, transactions, dates) -> dates.map { Triple(it, account, transactions) } }
            .sortedBy { it.first }
        for ((date, account, transactions) in work) {
            val closes = closesOn(date, calculator.heldSymbolsOn(date, transactions, method), tradingDays)
            val values = calculator.snapshotOn(
                date = date,
                transactions = transactions,
                closes = closes,
                cashManagementEnabled = account.isCashManagementEnabled,
                initialBalance = account.initialBalance,
                settings = settings,
                method = method,
                includeDividends = includeDividends
            )
            if (assetHistoryRepository.insertIfAbsent(
                    accountId = account.id,
                    date = date,
                    totalAssets = values.totalAssets,
                    cashBalance = values.cashBalance,
                    investedCapital = values.investedCapital
                )
            ) written++
            done++
            onProgress(done, total)
        }
        return written
    }

    /**
     * 交易代號 → D 的收盤。停牌（代號不在當天收盤檔）時往前找最多 [MAX_LOOKBACK_DAYS] 個交易日沿用停牌前收盤，
     * 都沒有就不放（退回平均成本）。往前找用已讀過的交易日清單，不另外打 trading-days。
     */
    private suspend fun closesOn(
        date: LocalDate,
        symbols: Set<String>,
        tradingDays: suspend (Int) -> List<LocalDate>
    ): Map<String, Double> {
        if (date < MissingSnapshotDates.FIRST_MARKET_DATE) return emptyMap()
        val codeBySymbol = symbols.mapNotNull { symbol -> TwSymbol.code(symbol)?.let { symbol to it } }.toMap()
        if (codeBySymbol.isEmpty()) return emptyMap()
        val dayCloses = marketDataRepository.closes(date, codeBySymbol.values.toSet()).orEmpty()
        var lookback: List<LocalDate>? = null
        return codeBySymbol.mapNotNull { (symbol, code) ->
            val close = dayCloses[code]?.close ?: run {
                val days = lookback ?: ((tradingDays(date.year - 1) + tradingDays(date.year))
                    .filter { it < date && it >= MissingSnapshotDates.FIRST_MARKET_DATE }
                    .sortedDescending()
                    .take(MAX_LOOKBACK_DAYS)).also { lookback = it }
                days.firstNotNullOfOrNull { marketDataRepository.close(it, code)?.close }
            }
            close?.let { symbol to it.toDouble() }
        }.toMap()
    }
}
