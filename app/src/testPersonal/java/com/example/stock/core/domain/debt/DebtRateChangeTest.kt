package com.example.stock.core.domain.debt

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 貸款利率調整的攤還（2026-12-20）。期待值用同一套規則逐期手算 */
class DebtRateChangeTest {

    /** 30 萬、2.4%、84 期，每月 15 號繳；沒調整時月付金 3,883 */
    private val loan = DebtRecord(
        type = DebtType.LOAN,
        name = "信貸",
        principal = 300_000L,
        annualRatePpm = 24_000L,
        startDate = LocalDate(2026, 1, 15),
        termMonths = 84
    )

    private val raiseTo3 = RateChange(effectiveDate = LocalDate(2027, 1, 1), annualRatePpm = 30_000L)

    @Test
    fun `沒有調整時和原本算法一樣`() {
        val status = DebtCalculator.loanStatus(loan, LocalDate(2027, 1, 15))
        assertEquals(12, status.paymentsMade)
        assertEquals(260_167L, status.balance)
        assertEquals(24_000L, status.annualRatePpm)
        assertEquals(3_883L, status.payment)
        assertTrue(status.paymentIsComputed)
        assertNull(status.lastRateChange)
        assertEquals(LocalDate(2033, 1, 15), DebtCalculator.payoffDate(loan))
    }

    @Test
    fun `調升利率：生效日之後那一期起用新利率，月付金用剩餘本金和剩下期數重算`() {
        val raised = loan.copy(rateChanges = listOf(raiseTo3))
        // 生效日之前繳的 11 期不變
        assertEquals(263_523L, DebtCalculator.remainingBalance(raised, LocalDate(2026, 12, 15)))
        // 2027-01-15 那期起 3%：263,523 剩 73 期重算 → 3,954
        val status = DebtCalculator.loanStatus(raised, LocalDate(2027, 1, 15))
        assertEquals(12, status.paymentsMade)
        assertEquals(260_228L, status.balance)
        assertEquals(30_000L, status.annualRatePpm)
        assertEquals(3_954L, status.payment)
        assertTrue(status.paymentIsComputed)
        assertEquals(raiseTo3, status.lastRateChange)
        assertEquals(256_925L, DebtCalculator.remainingBalance(raised, LocalDate(2027, 2, 15)))
        assertEquals(3_931L, DebtCalculator.remainingBalance(raised, LocalDate(2032, 12, 15)))
        // 期數不變，最後一期吸收四捨五入
        assertEquals(0L, DebtCalculator.remainingBalance(raised, LocalDate(2033, 1, 15)))
        assertEquals(LocalDate(2033, 1, 15), DebtCalculator.payoffDate(raised))
    }

    @Test
    fun `生效日剛好是繳款日：那一期還是舊利率，下一期才改`() {
        val onDueDate = loan.copy(rateChanges = listOf(raiseTo3.copy(effectiveDate = LocalDate(2027, 1, 15))))
        assertEquals(260_167L, DebtCalculator.remainingBalance(onDueDate, LocalDate(2027, 1, 15)))
        assertEquals(256_864L, DebtCalculator.remainingBalance(onDueDate, LocalDate(2027, 2, 15)))
        assertEquals(3_953L, DebtCalculator.loanStatus(onDueDate, LocalDate(2027, 1, 20)).payment)
    }

    @Test
    fun `填了銀行的月付金就用填的，繳得多會提早繳完`() {
        val fixed = loan.copy(rateChanges = listOf(raiseTo3.copy(monthlyPayment = 5_000L)))
        val status = DebtCalculator.loanStatus(fixed, LocalDate(2027, 1, 15))
        assertEquals(259_182L, status.balance)
        assertEquals(5_000L, status.payment)
        assertFalse(status.paymentIsComputed)
        assertEquals(LocalDate(2031, 9, 15), DebtCalculator.payoffDate(fixed))
        // 繳完之後已繳期數停在還清那一期
        assertEquals(68, DebtCalculator.loanStatus(fixed, LocalDate(2032, 6, 1)).paymentsMade)
        assertEquals(0L, DebtCalculator.remainingBalance(fixed, LocalDate(2032, 6, 1)))
    }

    @Test
    fun `調整兩次：每次都從當時的剩餘重算`() {
        val twice = loan.copy(
            rateChanges = listOf(
                // 故意倒著放：照生效日套用
                RateChange(effectiveDate = LocalDate(2028, 1, 1), annualRatePpm = 20_000L),
                raiseTo3
            )
        )
        assertEquals(219_949L, DebtCalculator.remainingBalance(twice, LocalDate(2028, 1, 15)))
        val status = DebtCalculator.loanStatus(twice, LocalDate(2028, 1, 15))
        assertEquals(20_000L, status.annualRatePpm)
        assertEquals(3_855L, status.payment)
        assertEquals(LocalDate(2028, 1, 1), status.lastRateChange?.effectiveDate)
        assertEquals(LocalDate(2033, 1, 15), DebtCalculator.payoffDate(twice))
    }

    @Test
    fun `還沒生效的調整：現在的利率不變，下一期的繳款日在生效日之後才改`() {
        val raised = loan.copy(rateChanges = listOf(raiseTo3))
        val before = DebtCalculator.loanStatus(raised, LocalDate(2026, 12, 1))
        assertEquals(24_000L, before.annualRatePpm)
        assertEquals(3_883L, before.payment)
        assertNull(before.lastRateChange)
        // 12-20 時下一期是 2027-01-15，已經在生效日之後
        assertEquals(30_000L, DebtCalculator.loanStatus(raised, LocalDate(2026, 12, 20)).annualRatePpm)
    }

    @Test
    fun `沒有期數的貸款：利率變了月付金不變，利息跟著變`() {
        val friend = DebtRecord(
            type = DebtType.LOAN,
            name = "親友",
            principal = 100_000L,
            annualRatePpm = 20_000L,
            startDate = LocalDate(2026, 1, 10),
            monthlyPayment = 2_000L,
            rateChanges = listOf(RateChange(effectiveDate = LocalDate(2026, 6, 1), annualRatePpm = 50_000L))
        )
        assertEquals(92_649L, DebtCalculator.remainingBalance(friend, LocalDate(2026, 5, 10)))
        assertEquals(91_035L, DebtCalculator.remainingBalance(friend, LocalDate(2026, 6, 10)))
        val status = DebtCalculator.loanStatus(friend, LocalDate(2026, 6, 10))
        assertEquals(2_000L, status.payment)
        assertFalse(status.paymentIsComputed)
        assertEquals(LocalDate(2030, 9, 10), DebtCalculator.payoffDate(friend))
    }

    @Test
    fun `這個月要付用調整後的月付金`() {
        val raised = loan.copy(rateChanges = listOf(raiseTo3))
        assertEquals(3_883L, DebtCalculator.monthlyOutflow(listOf(raised), LocalDate(2026, 11, 20)))
        assertEquals(3_954L, DebtCalculator.monthlyOutflow(listOf(raised), LocalDate(2027, 3, 1)))
    }

    @Test
    fun `月付金比期數算的多：預計繳完是剩餘變 0 那一期，不是最後一期`() {
        // 學貸：147,117、0.78%、84 期、每月繳 2,878，撥款日 2025-04-30
        val studentLoan = DebtRecord(
            type = DebtType.LOAN,
            name = "學貸",
            principal = 147_117L,
            annualRatePpm = 7_800L,
            startDate = LocalDate(2025, 4, 30),
            termMonths = 84,
            monthlyPayment = 2_878L
        )
        assertEquals(93_942L, DebtCalculator.remainingBalance(studentLoan, LocalDate(2026, 12, 20)))
        assertEquals(19, DebtCalculator.loanStatus(studentLoan, LocalDate(2026, 12, 20)).paymentsMade)
        assertEquals(LocalDate(2029, 9, 30), DebtCalculator.payoffDate(studentLoan))
    }
}
