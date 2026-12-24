package com.example.stock.feature.hedge.debt

import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.debt.PledgeAlertLevel
import com.example.stock.core.domain.debt.PledgeAlertThresholds
import com.example.stock.core.domain.debt.PledgeCompany
import com.example.stock.core.domain.debt.PledgeGroup
import com.example.stock.core.domain.debt.PledgeRatioMode
import com.example.stock.feature.hedge.alert.pledgeRatioRows
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 負債分頁一家質押公司那一區顯示什麼（2026-12-23）；數字都是編的 */
class PledgeGroupRowTest {

    private val today = LocalDate(2026, 12, 23)

    private fun pledge(
        id: Long,
        shares: Long?,
        symbol: String? = "0050",
        startDate: LocalDate = LocalDate(2026, 1, 1),
        principal: Long = 100_000
    ) =
        DebtRecord(
            id = id,
            type = DebtType.PLEDGE,
            name = "測試證金",
            principal = principal,
            annualRatePpm = 30_000,
            startDate = startDate,
            pledgedSymbol = symbol,
            pledgedShares = shares,
            pledgeCompanyId = 5
        )

    private fun company(separate: Boolean) =
        PledgeCompany(5, "測試證金", if (separate) PledgeRatioMode.SEPARATE else PledgeRatioMode.COMBINED)

    private fun row(vararg records: DebtRecord, separate: Boolean = false, price: String? = "100"): PledgeGroupRow {
        val quotes = price?.let { mapOf("0050" to BigDecimal(it)) }.orEmpty()
        val group = PledgeGroup.groupsOf(records.toList(), quotes, today, listOf(company(separate))).single()
        val rows = records.associate { it.id to DebtRow.of(it, today, quotes) }
        return PledgeGroupRow.of(group, rows, PledgeAlertThresholds.DEFAULT)
    }

    @Test
    fun combined_alertOnCompany_notOnRows() {
        val row = row(pledge(1, 1500), pledge(2, 1700))
        assertEquals(200_000L, row.totalLoan)
        assertEquals(160.0, row.combined.percent!!, 1e-9)
        assertEquals(PledgeAlertLevel.WATCH, row.combinedLevel)
        assertFalse(row.rowsShowAlert)
    }

    @Test
    fun separate_orSingleRecord_alertOnRows() {
        assertTrue(row(pledge(1, 1500), pledge(2, 1700), separate = true).rowsShowAlert)
        assertTrue(row(pledge(1, 1500)).rowsShowAlert)
        assertTrue(row(pledge(1, 1500), separate = true).combinedHints().isEmpty())
    }

    @Test
    fun hints_sayWhatIsMissing() {
        val noQuote = row(pledge(1, 3000), pledge(2, 3000), price = null)
        assertTrue(noQuote.rowsShowAlert)
        assertTrue(noQuote.combinedHints().single().contains("0050"))

        val noStock = row(pledge(1, 5000), pledge(2, null, symbol = null))
        assertTrue(noStock.combinedHints().single().contains("1 筆沒填質押股票"))

        val future = row(pledge(1, 3000), pledge(2, 3000, startDate = LocalDate(2027, 1, 1)))
        assertEquals(100_000L, future.totalLoan)
        assertTrue(future.combinedHints().single().contains("日期還沒到"))
    }

    @Test
    fun hints_warnWhenOneRecordAloneIsLower() {
        // 整合 (4000 + 1400) × 100 ÷ 200,000 = 270%，第二筆單獨 140%
        val row = row(pledge(1, 4000), pledge(2, 1400))
        assertEquals(PledgeAlertLevel.OK, row.combinedLevel)
        assertTrue(row.combinedHints().single().contains("1 筆單獨看"))
        assertTrue(row(pledge(1, 4000), pledge(2, 3000)).combinedHints().isEmpty())
    }

    @Test
    fun collateralOnly_hints() {
        // 第一筆單獨 140%，補了擔保品後整合 340%：不再提醒單獨看偏低
        val added = row(pledge(1, 1400), pledge(2, 2000, principal = 0))
        assertEquals(340.0, added.combined.percent!!, 1e-9)
        assertEquals(100_000L, added.totalLoan)
        assertEquals(200_000L, added.rows[1].pledgedValue)
        assertTrue(added.combinedHints().isEmpty())
        assertEquals(null, added.modeHint())

        val unpriced = row(pledge(1, 1400), pledge(2, 2000, symbol = "0056", principal = 0))
        assertEquals(140.0, unpriced.combined.percent!!, 1e-9)
        assertTrue(unpriced.combinedHints().single().contains("0056"))

        val noLoan = row(pledge(1, 1000, principal = 0), pledge(2, 2000, principal = 0))
        assertTrue(noLoan.modeHint()!!.contains("沒有借款"))
        assertTrue(noLoan.combinedHints().isEmpty())
        assertEquals(0L, noLoan.totalLoan)
    }

    @Test
    fun alertPage_skipsCollateralInSeparateMode() {
        val records = listOf(pledge(1, 1400), pledge(2, 2000, principal = 0))
        val quotes = mapOf("0050" to BigDecimal("100"))
        fun labels(separate: Boolean) =
            pledgeRatioRows(PledgeGroup.groupsOf(records, quotes, today, listOf(company(separate))), quotes).map { it.ratioPct }
        assertEquals(listOf(340.0), labels(false))
        assertEquals(listOf(140.0), labels(true))
    }

    @Test
    fun alertPage_listsWhatNotificationsLookAt() {
        val records = listOf(pledge(1, 4000), pledge(2, 1400))
        val quotes = mapOf("0050" to BigDecimal("100"))
        fun labels(quotes: Map<String, BigDecimal>, separate: Boolean) =
            pledgeRatioRows(PledgeGroup.groupsOf(records, quotes, today, listOf(company(separate))), quotes).map { it.label to it.ratioPct }
        assertEquals(listOf("測試證金（整合 2 筆）" to 270.0), labels(quotes, false))
        assertEquals(listOf("測試證金（0050）" to 400.0, "測試證金（0050）" to 140.0), labels(quotes, true))
        assertEquals(listOf("測試證金（0050）" to null, "測試證金（0050）" to null), labels(emptyMap(), false))
    }

    @Test
    fun interest_isListedSeparately_andNotInRatioOrLoanTotal() {
        // 1/1 到 12/23 是 356 天：100,000 × 3% ÷ 365 × 356 = 2,926
        val row = row(pledge(1, 1500), pledge(2, 1700))
        assertEquals(200_000L, row.totalLoan)
        assertEquals(5_852L, row.totalInterest)
        assertEquals(102_926L, row.rows[0].remaining)
        assertEquals(160.0, row.combined.percent!!, 1e-9)

        val future = row(pledge(1, 1500, startDate = LocalDate(2027, 1, 1)))
        assertEquals(0L, future.totalInterest)
        assertEquals(null, future.rows[0].pledge)
    }
}
