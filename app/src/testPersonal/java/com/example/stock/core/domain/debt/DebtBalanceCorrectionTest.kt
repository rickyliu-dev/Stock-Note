package com.example.stock.core.domain.debt

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 貸款剩餘本金校正（2026-12-22）。期待值用同一套規則逐期手算 */
class DebtBalanceCorrectionTest {

    /** 學貸：201,172、1.78%、84 期、每月 2,878，2026-09-30 起 0.78% */
    private val studentLoan = DebtRecord(
        type = DebtType.LOAN,
        name = "學貸",
        principal = 201_172L,
        annualRatePpm = 17_800L,
        startDate = LocalDate(2025, 4, 30),
        termMonths = 84,
        monthlyPayment = 2_878L,
        rateChanges = listOf(RateChange(LocalDate(2026, 9, 30), 7_800L, 2_878L))
    )

    private val bankFigure = BalanceCorrection(LocalDate(2026, 12, 22), 147_117L)

    @Test
    fun `沒校正時照攤還算`() {
        val status = DebtCalculator.loanStatus(studentLoan, LocalDate(2026, 12, 22))
        assertEquals(19, status.paymentsMade)
        assertEquals(151_240L, status.balance)
        assertNull(status.lastCorrection)
    }

    @Test
    fun `校正後剩餘就是銀行的數字，之後從這裡往下算`() {
        val corrected = studentLoan.copy(balanceCorrections = listOf(bankFigure))
        val status = DebtCalculator.loanStatus(corrected, LocalDate(2026, 12, 22))
        assertEquals(19, status.paymentsMade)
        assertEquals(147_117L, status.balance)
        assertEquals(bankFigure, status.lastCorrection)
        assertEquals(2_878L, status.payment)
        // 下一期 2026-12-30 還沒到
        assertEquals(147_117L, DebtCalculator.remainingBalance(corrected, LocalDate(2026, 12, 29)))
        // 147,117 + 利息 96 − 2,878
        assertEquals(144_335L, DebtCalculator.remainingBalance(corrected, LocalDate(2026, 12, 30)))
        assertEquals(LocalDate(2031, 4, 30), DebtCalculator.payoffDate(corrected))
        // 校正那天以前的日子不受影響
        assertEquals(
            DebtCalculator.remainingBalance(studentLoan, LocalDate(2026, 12, 1)),
            DebtCalculator.remainingBalance(corrected, LocalDate(2026, 12, 1))
        )
    }

    @Test
    fun `每一期都可以校正，用那天以前最新的一筆`() {
        val corrected = studentLoan.copy(
            balanceCorrections = listOf(
                BalanceCorrection(LocalDate(2027, 1, 5), 144_000L),
                bankFigure
            )
        )
        assertEquals(147_117L, DebtCalculator.remainingBalance(corrected, LocalDate(2026, 12, 25)))
        // 2026-12-30 那期算完是 144,335，1/5 校正成 144,000
        assertEquals(144_335L, DebtCalculator.remainingBalance(corrected, LocalDate(2027, 1, 4)))
        val status = DebtCalculator.loanStatus(corrected, LocalDate(2027, 1, 5))
        assertEquals(144_000L, status.balance)
        assertEquals(LocalDate(2027, 1, 5), status.lastCorrection?.date)
    }

    @Test
    fun `月付金是用期數算的：校正後用剩餘和剩下的期數重算`() {
        val loan = DebtRecord(
            type = DebtType.LOAN,
            name = "信貸",
            principal = 300_000L,
            annualRatePpm = 24_000L,
            startDate = LocalDate(2026, 1, 15),
            termMonths = 84,
            balanceCorrections = listOf(BalanceCorrection(LocalDate(2026, 12, 20), 250_000L))
        )
        val status = DebtCalculator.loanStatus(loan, LocalDate(2026, 12, 20))
        assertEquals(11, status.paymentsMade)
        assertEquals(250_000L, status.balance)
        // 250,000、2.4%、剩 73 期
        assertEquals(3_684L, status.payment)
        assertEquals(246_816L, DebtCalculator.remainingBalance(loan, LocalDate(2027, 1, 15)))
        assertEquals(LocalDate(2033, 1, 15), DebtCalculator.payoffDate(loan))
    }

    @Test
    fun `校正成 0 就是繳完了`() {
        val paid = studentLoan.copy(balanceCorrections = listOf(BalanceCorrection(LocalDate(2026, 12, 22), 0L)))
        assertEquals(0L, DebtCalculator.remainingBalance(paid, LocalDate(2026, 12, 22)))
        assertEquals(0L, DebtCalculator.monthlyOutflow(listOf(paid), LocalDate(2026, 12, 22)))
        // 校正那天以前最後一期（2026-11-30）就算繳完
        assertEquals(LocalDate(2026, 11, 30), DebtCalculator.payoffDate(paid))
    }

    @Test
    fun `App 算到繳完但銀行說還有剩：照校正繼續算`() {
        val tooFast = studentLoan.copy(
            monthlyPayment = 50_000L,
            rateChanges = emptyList(),
            balanceCorrections = listOf(BalanceCorrection(LocalDate(2025, 12, 1), 10_000L))
        )
        assertEquals(10_000L, DebtCalculator.remainingBalance(tooFast, LocalDate(2025, 12, 1)))
        assertEquals(LocalDate(2025, 12, 30), DebtCalculator.payoffDate(tooFast))
    }
}
