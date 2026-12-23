package com.example.stock.core.domain.debt

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 貸款利息算法：每月固定 vs 實際天數（2026-12-22） */
class DebtInterestMethodTest {

    private val loan = DebtRecord(
        type = DebtType.LOAN,
        name = "信貸",
        principal = 300_000L,
        annualRatePpm = 24_000L,
        startDate = LocalDate(2026, 1, 15),
        termMonths = 84
    )
    private val byDays = loan.copy(interestMethod = InterestMethod.ACTUAL_DAYS)

    @Test
    fun `每月固定：利息 = 剩餘 × 年利率 ÷ 12`() {
        // 300,000 × 2.4% ÷ 12 = 600
        assertEquals(296_717L, DebtCalculator.remainingBalance(loan, LocalDate(2026, 2, 15)))
    }

    @Test
    fun `實際天數：利息 = 剩餘 × 年利率 ÷ 365 × 天數，大月多、二月少`() {
        // 1/15 → 2/15 是 31 天：300,000 × 2.4% ÷ 365 × 31 = 611.5 → 612
        assertEquals(296_729L, DebtCalculator.remainingBalance(byDays, LocalDate(2026, 2, 15)))
        // 2/15 → 3/15 是 28 天：296,729 × 2.4% ÷ 365 × 28 = 546.3 → 546
        assertEquals(293_392L, DebtCalculator.remainingBalance(byDays, LocalDate(2026, 3, 15)))
        // 月付金一樣用期數公式算，最後一期歸零
        assertEquals(3_883L, DebtCalculator.loanStatus(byDays, LocalDate(2026, 3, 15)).payment)
        assertEquals(0L, DebtCalculator.remainingBalance(byDays, LocalDate(2033, 1, 15)))
    }

    @Test
    fun `實際天數也吃校正`() {
        val corrected = byDays.copy(balanceCorrections = listOf(BalanceCorrection(LocalDate(2026, 2, 20), 290_000L)))
        assertEquals(290_000L, DebtCalculator.remainingBalance(corrected, LocalDate(2026, 2, 20)))
    }

    @Test
    fun `質押固定每月算`() {
        val pledge = DebtRecord(
            type = DebtType.PLEDGE,
            name = "質押",
            principal = 500_000L,
            annualRatePpm = 39_800L,
            startDate = LocalDate(2026, 11, 1),
            interestMethod = InterestMethod.ACTUAL_DAYS,
            pledgeCompanyId = 1L
        )
        assertEquals(InterestMethod.MONTHLY, DebtValidator.normalize(pledge).interestMethod)
        assertEquals(InterestMethod.ACTUAL_DAYS, DebtValidator.normalize(byDays).interestMethod)
    }
}
