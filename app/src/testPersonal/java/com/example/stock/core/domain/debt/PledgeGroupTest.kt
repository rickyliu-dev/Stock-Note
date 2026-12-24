package com.example.stock.core.domain.debt

import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 質押照公司分、整合維持率（2026-12-23）；數字都是編的 */
class PledgeGroupTest {

    private val today = LocalDate(2026, 12, 23)

    private fun pledge(
        id: Long,
        companyId: Long? = 5,
        principal: Long = 100_000,
        symbol: String? = "0050",
        shares: Long? = 1000,
        startDate: LocalDate = LocalDate(2026, 1, 1)
    ) = DebtRecord(
        id = id,
        type = DebtType.PLEDGE,
        name = "質押$companyId",
        principal = principal,
        annualRatePpm = 30_000L,
        startDate = startDate,
        pledgedSymbol = symbol,
        pledgedShares = shares,
        pledgeCompanyId = companyId
    )

    private fun groups(
        vararg records: DebtRecord,
        quotes: Map<String, String> = mapOf("0050" to "200", "0056" to "40"),
        companies: List<PledgeCompany> = listOf(PledgeCompany(5, "測試證金"))
    ) = PledgeGroup.groupsOf(records.toList(), quotes.mapValues { BigDecimal(it.value) }, today, companies)

    @Test
    fun keyOf_ignoresSpacesAndCase() {
        assertEquals(PledgeCompany.keyOf("測試證金"), PledgeCompany.keyOf(" 測試　證 金"))
        assertEquals(PledgeCompany.keyOf("ABC 證券"), PledgeCompany.keyOf("abc證券"))
    }

    @Test
    fun pledgesGoUnderTheirCompany_emptyCompanyStays_loansLeftOut() {
        val loan = DebtRecord(9, DebtType.LOAN, "測試證金", 50_000, 0, LocalDate(2026, 1, 1))
        val companies = listOf(PledgeCompany(5, "甲"), PledgeCompany(6, "乙"), PledgeCompany(7, "丙"))
        val result = groups(pledge(1, companyId = 7), pledge(2), pledge(3, companyId = 7), loan, companies = companies)
        assertEquals(listOf("甲", "乙", "丙"), result.map { it.company.name })
        assertEquals(listOf(listOf(2L), emptyList(), listOf(1L, 3L)), result.map { group -> group.records.map { it.id } })
        assertFalse(result[1].usesCombined)
    }

    @Test
    fun pledgeWithoutKnownCompany_isStillListed_andSeparate() {
        val result = groups(pledge(1), pledge(2, companyId = 99), pledge(3, companyId = null))
        assertEquals(setOf(1L, 2L, 3L), result.flatMap { group -> group.records.map { it.id } }.toSet())
        result.drop(1).forEach { group ->
            assertEquals(0L, group.company.id)
            assertFalse(group.usesCombined)
        }
    }

    @Test
    fun combined_isTotalValueOverTotalLoan() {
        // (1000 × 200 + 5000 × 40) ÷ (100,000 + 150,000) = 160%
        val group = groups(pledge(1), pledge(2, principal = 150_000, symbol = "0056", shares = 5000)).single()
        assertEquals(PledgeRatioMode.COMBINED, group.company.ratioMode)
        assertEquals(160.0, group.combined.percent!!, 1e-9)
        assertTrue(group.usesCombined)
    }

    @Test
    fun separate_isNotUsedForAlerts() {
        val group = groups(pledge(1), pledge(2), companies = listOf(PledgeCompany(5, "測試證金", PledgeRatioMode.SEPARATE))).single()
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
    fun collateralOnly_raisesCombinedRatio_withoutAddingLoan() {
        // 有借款那筆 1000 × 200 ÷ 100,000 = 200%；再補 0056 2500 × 40 = 100,000 → 300%
        val collateral = pledge(2, principal = 0, symbol = "0056", shares = 2500)
        val combined = groups(pledge(1), collateral).single().combined
        assertEquals(300.0, combined.percent!!, 1e-9)
        assertFalse(combined.hasOnlyCollateral)
        // 只多 pledge(1) 自己 356 天的利息，擔保品沒有利息
        assertEquals(102_926L, DebtCalculator.totalDebt(listOf(pledge(1), collateral), today))
        assertEquals(250L, DebtCalculator.monthlyOutflow(listOf(pledge(1), collateral), today))
        assertNull(DebtCalculator.pledgeMaintenancePercent(collateral, 40.0))
    }

    @Test
    fun collateralOnly_withoutQuote_isLeftOut_ratioStays() {
        val combined = groups(pledge(1), pledge(2, principal = 0, symbol = "00878")).single().combined
        assertEquals(200.0, combined.percent!!, 1e-9)
        assertEquals(listOf(2L), combined.unpricedCollateral.map { it.id })
        assertTrue(combined.missingQuoteSymbols.isEmpty())
    }

    @Test
    fun onlyCollateral_hasNoRatio_butStaysListed() {
        val group = groups(pledge(1, principal = 0)).single()
        assertEquals(1, group.records.size)
        assertNull(group.combined.percent)
        assertTrue(group.combined.hasOnlyCollateral)
        assertFalse(group.usesCombined)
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
