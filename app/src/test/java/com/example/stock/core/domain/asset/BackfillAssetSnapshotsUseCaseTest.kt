package com.example.stock.core.domain.asset

import com.example.stock.core.domain.FinancialCalculator
import com.example.stock.core.domain.model.Account
import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.repository.AssetHistoryRepository
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.market.DailyClose
import com.example.stock.core.domain.market.MarketDataRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.math.BigDecimal
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class BackfillAssetSnapshotsUseCaseTest {

    private val transactions = mockk<TransactionRepository>()
    private val market = mockk<MarketDataRepository>()
    private val history = mockk<AssetHistoryRepository>()
    private val settings = mockk<SettingsRepository>()
    private val financial = mockk<FinancialCalculator>()

    /** 寫入的快照：(帳戶, 日期) → 總資產 */
    private val written = mutableMapOf<Pair<Long, String>, Double>()
    private val existing = mutableMapOf<Long, Set<String>>()

    private lateinit var useCase: BackfillAssetSnapshotsUseCase

    private fun d(text: String) = LocalDate.parse(text)

    private var nextId = 1L
    private fun tx(account: Long, type: TransactionType, symbol: String, date: String, price: Double = 0.0, shares: Int = 0) =
        TransactionItem(
            id = nextId++, accountId = account, type = type, symbol = symbol, name = symbol,
            price = price, shares = shares, date = d(date), fee = 0.0, note = "",
            dividend = 0.0, total = 0.0, participatingShares = 0
        )

    private fun close(price: String) = DailyClose(null, null, null, BigDecimal(price), null, 0L, false)

    @Before
    fun setUp() {
        every { financial.isTaiwanEtf(any()) } returns false
        every { financial.calculateTax(any(), any()) } returns 0.0
        every { financial.calculateFee(any(), any(), any(), any()) } returns 0.0
        every { settings.twSettingsFlow } returns flowOf(SettingsRepository.TwSettings(showPreDeduct = false))
        every { settings.costBasisMethodFlow } returns flowOf(CostBasisMethod.AVERAGE_COST)
        every { settings.includeDividendsFlow } returns flowOf(true)
        coEvery { history.existingDates(any()) } answers { existing[firstArg()] ?: emptySet() }
        coEvery { history.insertIfAbsent(any(), any(), any(), any(), any()) } answers {
            written[firstArg<Long>() to secondArg<LocalDate>().toString()] = thirdArg()
            true
        }
        coEvery { market.closes(any(), any()) } returns emptyMap()
        coEvery { market.close(any(), any()) } returns null
        useCase = BackfillAssetSnapshotsUseCase(
            transactions, market, history, settings,
            AssetSnapshotCalculator(GetStockInventoryUseCase(financial))
        )
    }

    private fun accounts(vararg pairs: Pair<Account, List<TransactionItem>>) {
        every { transactions.allAccounts } returns flowOf(pairs.map { it.first })
        pairs.forEach { (account, items) -> every { transactions.transactionsByAccount(account.id) } returns flowOf(items) }
    }

    @Test
    fun `分割前後各一天用當天股數乘當天收盤`() = runTest {
        accounts(
            Account(id = 1, name = "長期") to listOf(
                tx(1, TransactionType.BUY, "0050.TW", "2025-06-10", price = 150.0, shares = 1000),
                tx(1, TransactionType.SPLIT, "0050.TW", "2025-06-18", shares = 3000)
            )
        )
        coEvery { market.latestCloseDate() } returns d("2025-06-18")
        coEvery { market.tradingDays(2025) } returns listOf(d("2025-06-10"), d("2025-06-18"))
        coEvery { market.closes(d("2025-06-10"), setOf("0050")) } returns mapOf("0050" to close("190"))
        coEvery { market.closes(d("2025-06-18"), setOf("0050")) } returns mapOf("0050" to close("50"))

        useCase(limitPerAccount = null)

        assertEquals(190_000.0, written[1L to "2025-06-10"]!!, 0.0)
        assertEquals(200_000.0, written[1L to "2025-06-18"]!!, 0.0)
    }

    @Test
    fun `兩個帳戶都補而且已經有的日期不覆蓋`() = runTest {
        accounts(
            Account(id = 1, name = "長期") to listOf(tx(1, TransactionType.BUY, "0050", "2026-01-05", price = 100.0, shares = 10)),
            Account(id = 2, name = "波段") to listOf(tx(2, TransactionType.BUY, "2330", "2026-01-05", price = 500.0, shares = 10))
        )
        existing[2L] = setOf("2026-01-06")
        coEvery { market.latestCloseDate() } returns d("2026-01-06")
        coEvery { market.tradingDays(2026) } returns listOf(d("2026-01-05"), d("2026-01-06"))
        coEvery { market.closes(any(), setOf("0050")) } returns mapOf("0050" to close("110"))
        coEvery { market.closes(any(), setOf("2330")) } returns mapOf("2330" to close("600"))

        val count = useCase(limitPerAccount = null)

        assertEquals(3, count)
        assertEquals(1_100.0, written[1L to "2026-01-05"]!!, 0.0)
        assertEquals(1_100.0, written[1L to "2026-01-06"]!!, 0.0)
        assertEquals(6_000.0, written[2L to "2026-01-05"]!!, 0.0)
        coVerify(exactly = 0) { history.insertIfAbsent(2L, d("2026-01-06"), any(), any(), any()) }
    }

    @Test
    fun `收盤沒有值時往前沿用停牌前收盤`() = runTest {
        accounts(Account(id = 1, name = "長期") to listOf(tx(1, TransactionType.BUY, "0050", "2025-06-10", price = 150.0, shares = 1000)))
        coEvery { market.latestCloseDate() } returns d("2025-06-12")
        coEvery { market.tradingDays(2024) } returns emptyList()
        coEvery { market.tradingDays(2025) } returns listOf(d("2025-06-10"), d("2025-06-12"))
        coEvery { market.closes(d("2025-06-10"), setOf("0050")) } returns mapOf("0050" to close("190"))
        coEvery { market.close(d("2025-06-10"), "0050") } returns close("190")

        useCase(limitPerAccount = null)

        assertEquals(190_000.0, written[1L to "2025-06-12"]!!, 0.0)
    }

    @Test
    fun `找不到任何收盤時退回平均成本`() = runTest {
        accounts(Account(id = 1, name = "長期") to listOf(tx(1, TransactionType.BUY, "0050", "2026-01-05", price = 150.0, shares = 1000)))
        coEvery { market.latestCloseDate() } returns d("2026-01-05")
        coEvery { market.tradingDays(2025) } returns emptyList()
        coEvery { market.tradingDays(2026) } returns listOf(d("2026-01-05"))

        useCase(limitPerAccount = null)

        assertEquals(150_000.0, written[1L to "2026-01-05"]!!, 0.0)
    }

    @Test
    fun `2020 年以前用週一到週五並退回平均成本`() = runTest {
        accounts(Account(id = 1, name = "長期") to listOf(tx(1, TransactionType.BUY, "0050", "2019-12-30", price = 100.0, shares = 1000)))
        coEvery { market.latestCloseDate() } returns d("2020-01-02")
        coEvery { market.tradingDays(2019) } returns null
        coEvery { market.tradingDays(2020) } returns listOf(d("2020-01-02"))
        coEvery { market.closes(d("2020-01-02"), setOf("0050")) } returns mapOf("0050" to close("120"))

        useCase(limitPerAccount = null)

        assertEquals(100_000.0, written[1L to "2019-12-30"]!!, 0.0)
        assertEquals(100_000.0, written[1L to "2019-12-31"]!!, 0.0)
        assertEquals(120_000.0, written[1L to "2020-01-02"]!!, 0.0)
        coVerify(exactly = 0) { market.closes(d("2019-12-30"), any()) }
    }

    @Test
    fun `定期補缺日每個帳戶最多 60 天並回報進度`() = runTest {
        val days = MissingSnapshotDates.weekdays(2026).take(100)
        accounts(Account(id = 1, name = "長期") to listOf(tx(1, TransactionType.BUY, "AAPL", days.first().toString(), price = 100.0, shares = 1)))
        coEvery { market.latestCloseDate() } returns days.last()
        coEvery { market.tradingDays(2026) } returns days
        val progress = mutableListOf<Pair<Int, Int>>()

        val count = useCase(onProgress = { done, total -> progress += done to total })

        assertEquals(60, count)
        assertEquals(60 to 60, progress.last())
        // 美股後端沒有收盤，不查
        coVerify(exactly = 0) { market.closes(any(), any()) }
    }

    @Test
    fun `第一次調整之前現金往前算不低於 0 而且賣出的錢留著`() = runTest {
        // 開現金管理、初始餘額 0、沒有記入金，12/03 才用「調整」設定現金（波段帳戶的情況）
        accounts(
            Account(id = 1, name = "波段", isCashManagementEnabled = true) to listOf(
                tx(1, TransactionType.BUY, "0050", "2026-01-05", price = 100.0, shares = 1000),
                tx(1, TransactionType.SELL, "0050", "2026-01-06", price = 110.0, shares = 1000),
                tx(1, TransactionType.ADJUSTMENT, "", "2026-01-07").copy(total = 50_000.0)
            )
        )
        coEvery { market.latestCloseDate() } returns d("2026-01-07")
        coEvery { market.tradingDays(2026) } returns listOf(d("2026-01-05"), d("2026-01-06"), d("2026-01-07"))
        coEvery { market.closes(d("2026-01-05"), setOf("0050")) } returns mapOf("0050" to close("90"))

        val count = useCase(limitPerAccount = null)

        assertEquals(3, count)
        // 調整前：買股錢不夠，現金停在 0，只算持股（不會是 90,000 − 100,000）
        assertEquals(90_000.0, written[1L to "2026-01-05"]!!, 0.0)
        // 賣光、調整前：賣出拿到的 110,000 留在現金
        assertEquals(110_000.0, written[1L to "2026-01-06"]!!, 0.0)
        // 調整當天起照實際餘額
        assertEquals(50_000.0, written[1L to "2026-01-07"]!!, 0.0)
    }
}
