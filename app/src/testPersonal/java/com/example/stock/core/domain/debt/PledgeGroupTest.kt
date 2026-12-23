package com.example.stock.core.domain.debt

import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 同一家公司的質押收成一組、整合維持率（2026-12-23）；數字都是編的 */
class PledgeGroupTest {

    private val today = LocalDate(2026, 12, 23)

    private fun pledge(
        id: Long,
        name: String = "測試證金",
        principal: Long = 100_000,
        symbol: String? = "0050",
        shares: Long? = 1000,
        startDate: LocalDate = LocalDate(2026, 1, 1)
    ) = DebtRecord(
        id = id,
        type = DebtType.PLEDGE,
        name = name,
        principal = principal,
        annualRatePpm = 30_000L,
        startDate = startDate,
        pledgedSymbol = symbol,
        pledgedShares = shares
    )

    private fun groups(
        vararg records: DebtRecord,
        quotes: Map<String, String> = mapOf("0050" to "200", "0056" to "40"),
        separate: Set<String> = emptySet()
    ) = PledgeGroup.groupsOf(records.toList(), quotes.mapValues { BigDecimal(it.value) }, today, separate)

    @Test
    fun sameName_ignoresSpacesAndCase_loansLeftOut() {
        val loan = DebtRecord(9, DebtType.LOAN, "測試證金", 50_000, 0, LocalDate(2026, 1, 1))
        val result = groups(pledge(1, "測試證金"), pledge(2, "ABC 證券"), pledge(3, " 測試　證 金"), pledge(4, "abc證券"), loan)
        assertEquals(listOf(listOf(1L, 3L), listOf(2L, 4L)), result.map { group -> group.records.map { it.id } })
        assertEquals(listOf("測試證金", "ABC 證券"), result.map { it.name })
    }

    @Test
    fun combined_isTotalValueOverTotalLoan() {
        // (1000 × 200 + 5000 × 40) ÷ (100,000 + 150,000) = 160%
        val group = groups(pledge(1), pledge(2, principal = 150_000, symbol = "0056", shares = 5000)).single()
        assertEquals(PledgeRatioMode.COMBINED, group.mode)
        assertEquals(160.0, group.combined.percent!!, 1e-9)
        assertTrue(group.usesCombined)
    }

    @Test
    fun separate_isNotUsedForAlerts() {
        val group = groups(pledge(1), pledge(2), separate = setOf("測試證金")).single()
        assertEquals(PledgeRatioMode.SEPARATE, group.mode)
        assertFalse(group.usesCombined)
    }

    @Test
    fun singleRecord_combinedEqualsItsOwnRatio() {
        val record = pledge(1, principal = 123_000)
        assertEquals(
            DebtCalculator.pledgeMaintenancePercent(record, 200.0)!!,
            groups(record).single().combined.percent!!,
            1e-9
        )
    }

    @Test
    fun missingStock_countsLoanWithZeroValue() {
        val combined = groups(pledge(1), pledge(2, symbol = null, shares = null)).single().combined
        assertEquals(100.0, combined.percent!!, 1e-9)
        assertEquals(listOf(2L), combined.missingStock.map { it.id })
        assertEquals(listOf(1L), combined.withStock.map { it.id })
    }

    @Test
    fun allMissingStock_hasNoRatio() {
        val group = groups(pledge(1, symbol = null, shares = null), pledge(2, symbol = null, shares = null)).single()
        assertNull(group.combined.percent)
        assertFalse(group.usesCombined)
    }

    @Test
    fun missingOrZeroQuote_hasNoRatio_andNamesSymbols() {
        val records = arrayOf(pledge(1), pledge(2, symbol = "0056"), pledge(3, symbol = "0056"), pledge(4, symbol = "00878"))
        val group = groups(*records, quotes = mapOf("0050" to "200", "00878" to "0")).single()
        assertNull(group.combined.percent)
        assertEquals(listOf("0056", "00878"), group.combined.missingQuoteSymbols)
        assertFalse(group.usesCombined)
    }

    @Test
    fun notStarted_leavesOutLoanAndStock_evenWithoutQuote() {
        val future = pledge(2, symbol = "00878", shares = 9000, startDate = LocalDate(2026, 12, 24))
        val combined = groups(pledge(1), future).single().combined
        assertEquals(200.0, combined.percent!!, 1e-9)
        assertEquals(listOf(2L), combined.notStarted.map { it.id })
        // 借款日當天就開始算
        assertEquals(1, groups(pledge(1, startDate = today)).single().combined.counted.size)
    }
}
