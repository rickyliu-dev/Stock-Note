package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.hedge.model.SpotAccount
import com.example.stock.core.domain.hedge.model.SpotHolding
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 整體資產（2026-12-18）：期貨權益數＋選的帳戶現金＋選的帳戶股票現值 */
class TotalAssetCalculatorTest {

    private val day = LocalDate(2026, 12, 18)
    private val main = SpotAccount(id = 1, name = "主帳戶", cashManagementEnabled = true)
    private val swing = SpotAccount(id = 2, name = "波段", cashManagementEnabled = true)
    private val noCash = SpotAccount(id = 3, name = "沒開現金", cashManagementEnabled = false)
    private val usd = SpotAccount(id = 4, name = "美股", currency = "USD", cashManagementEnabled = true)
    private val accounts = listOf(main, swing, noCash, usd)

    private val holdings = listOf(
        SpotHolding(accountId = 1, symbol = "0050", shares = BigDecimal("1000"), price = BigDecimal("200.5")),
        SpotHolding(accountId = 2, symbol = "2330", shares = BigDecimal("100"), price = BigDecimal("1000")),
        SpotHolding(accountId = 3, symbol = "00631L", shares = BigDecimal("50"), price = BigDecimal("300")),
        SpotHolding(accountId = 4, symbol = "VOO", shares = BigDecimal("10"), price = BigDecimal("500"), currency = "USD")
    )
    private val cash = mapOf(
        1L to BigDecimal("50000.4"),
        2L to BigDecimal("20000"),
        4L to BigDecimal("999")
    )

    private fun compute(selected: Set<Long>?, equity: Long? = 120_000L) =
        TotalAssetCalculator.compute(day, accounts, holdings, cash, selected, equity)

    @Test
    fun `還沒選過帳戶時算全部新台幣帳戶，外幣帳戶不算`() {
        val result = compute(selected = null)

        assertEquals(120_000L, result.futuresEquity)
        assertEquals(70_000L, result.cash)
        // 200,500 + 100,000 + 15,000
        assertEquals(315_500L, result.stockValue)
        assertEquals(505_500L, result.total)
        assertTrue(result.hasFuturesEquity)
    }

    @Test
    fun `只算勾選的帳戶，多選`() {
        val result = compute(selected = setOf(1L, 3L))

        assertEquals(50_000L, result.cash)
        assertEquals(215_500L, result.stockValue)
    }

    @Test
    fun `一個都沒選時只剩期貨權益`() {
        val result = compute(selected = emptySet())

        assertEquals(0L, result.cash)
        assertEquals(0L, result.stockValue)
        assertEquals(120_000L, result.total)
    }

    @Test
    fun `選到外幣帳戶或已刪除的帳戶會被忽略`() {
        assertEquals(setOf(1L), TotalAssetCalculator.effectiveAccountIds(accounts, setOf(1L, 4L, 99L)))
    }

    @Test
    fun `還沒有權益數時期貨算 0 並標示`() {
        val result = compute(selected = null, equity = null)

        assertEquals(0L, result.futuresEquity)
        assertFalse(result.hasFuturesEquity)
    }

    @Test
    fun `負債一起存，淨值是資產合計扣負債`() {
        val result = TotalAssetCalculator.compute(day, accounts, holdings, cash, null, 120_000L, debt = 800_000L)

        assertEquals(800_000L, result.debt)
        assertEquals(result.total - 800_000L, result.net)
    }

    @Test
    fun `舊的點沒有負債時用負債紀錄推回那天，有存的不動`() {
        val loan = DebtRecord(
            type = DebtType.LOAN,
            name = "信貸",
            principal = 300_000L,
            annualRatePpm = 24_000L,
            startDate = LocalDate(2026, 1, 15),
            termMonths = 84
        )
        val pledge = DebtRecord(
            type = DebtType.PLEDGE,
            name = "質押",
            principal = 500_000L,
            annualRatePpm = 39_800L,
            startDate = LocalDate(2026, 12, 18)
        )
        val old = TotalAssetSnapshot(LocalDate(2026, 2, 15), futuresEquity = 0L, cash = 0L, stockValue = 1_000_000L)
        val saved = old.copy(date = day, debt = 123L)

        val filled = TotalAssetCalculator.fillMissingDebt(listOf(old, saved), listOf(loan, pledge))

        // 2/15 繳完第一期剩 296,717；質押 12/18 才借，那天不算
        assertEquals(296_717L, filled[0].debt)
        assertEquals(1_000_000L - 296_717L, filled[0].net)
        assertEquals(123L, filled[1].debt)
    }
}
