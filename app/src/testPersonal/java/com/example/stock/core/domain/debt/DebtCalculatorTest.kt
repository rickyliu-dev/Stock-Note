package com.example.stock.core.domain.debt

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 質押和貸款的計算（2026-12-18） */
class DebtCalculatorTest {

    private val loan = DebtRecord(
        type = DebtType.LOAN,
        name = "信貸",
        principal = 300_000L,
        annualRatePpm = 24_000L,
        startDate = LocalDate(2026, 1, 15),
        termMonths = 84
    )

    private val pledge = DebtRecord(
        type = DebtType.PLEDGE,
        name = "元大質押",
        principal = 500_000L,
        annualRatePpm = 39_800L,
        startDate = LocalDate(2026, 11, 1),
        pledgedSymbol = "0050",
        pledgedShares = 5_000L
    )

    @Test
    fun `本息平均攤還的月付金`() {
        // 300,000 × 0.002 ÷ (1 − 1.002^−84) = 3,883.39
        assertEquals(3_883L, DebtCalculator.amortizedPayment(300_000L, 24_000L, 84))
        assertEquals(3_883L, DebtCalculator.monthlyPayment(loan))
    }

    @Test
    fun `利率 0 的月付金是本金除以期數`() {
        assertEquals(14_286L, DebtCalculator.amortizedPayment(100_000L, 0L, 7))
    }

    @Test
    fun `自己填的月付金優先`() {
        assertEquals(3_900L, DebtCalculator.monthlyPayment(loan.copy(monthlyPayment = 3_900L)))
    }

    @Test
    fun `每月同一天繳一期，當天算已繳`() {
        assertEquals(0, DebtCalculator.paymentsMade(loan, LocalDate(2026, 2, 14)))
        assertEquals(1, DebtCalculator.paymentsMade(loan, LocalDate(2026, 2, 15)))
        assertEquals(11, DebtCalculator.paymentsMade(loan, LocalDate(2027, 1, 14)))
        assertEquals(12, DebtCalculator.paymentsMade(loan, LocalDate(2027, 1, 15)))
        // 最多到期數
        assertEquals(84, DebtCalculator.paymentsMade(loan, LocalDate(2040, 1, 1)))
    }

    @Test
    fun `31 號撥款遇到小月算月底`() {
        val endOfMonth = loan.copy(startDate = LocalDate(2026, 1, 31))
        assertEquals(0, DebtCalculator.paymentsMade(endOfMonth, LocalDate(2026, 2, 27)))
        assertEquals(1, DebtCalculator.paymentsMade(endOfMonth, LocalDate(2026, 2, 28)))
    }

    @Test
    fun `剩餘本金照攤還算，每期利息四捨五入`() {
        assertEquals(300_000L, DebtCalculator.remainingBalance(loan, LocalDate(2026, 1, 15)))
        // 第一期：利息 600，還本 3,283
        assertEquals(296_717L, DebtCalculator.remainingBalance(loan, LocalDate(2026, 2, 15)))
        assertEquals(263_523L, DebtCalculator.remainingBalance(loan, LocalDate(2027, 1, 14)))
        assertEquals(260_167L, DebtCalculator.remainingBalance(loan, LocalDate(2027, 1, 15)))
        assertEquals(3_909L, DebtCalculator.remainingBalance(loan, LocalDate(2032, 12, 15)))
    }

    @Test
    fun `最後一期繳完是 0，吸收四捨五入的差`() {
        assertEquals(0L, DebtCalculator.remainingBalance(loan, LocalDate(2033, 1, 15)))
        assertEquals(LocalDate(2033, 1, 15), DebtCalculator.payoffDate(loan))
    }

    @Test
    fun `撥款日之前不算負債`() {
        assertEquals(0L, DebtCalculator.remainingBalance(loan, LocalDate(2026, 1, 14)))
        assertEquals(0L, DebtCalculator.remainingBalance(pledge, LocalDate(2026, 10, 31)))
    }

    @Test
    fun `沒有期數但有月付金：一期一期扣到 0`() {
        val friend = DebtRecord(
            type = DebtType.LOAN,
            name = "向朋友借",
            principal = 8_000L,
            annualRatePpm = 0L,
            startDate = LocalDate(2026, 6, 1),
            monthlyPayment = 1_000L
        )
        // 7/1 到 12/1 繳了 6 期
        assertEquals(2_000L, DebtCalculator.remainingBalance(friend, LocalDate(2026, 12, 18)))
        assertEquals(0L, DebtCalculator.remainingBalance(friend, LocalDate(2027, 3, 1)))
        assertEquals(LocalDate(2027, 2, 1), DebtCalculator.payoffDate(friend))
    }

    @Test
    fun `沒有期數也沒有月付金：剩餘一直是本金`() {
        val open = loan.copy(termMonths = null)
        assertNull(DebtCalculator.monthlyPayment(open))
        assertEquals(300_000L, DebtCalculator.remainingBalance(open, LocalDate(2030, 1, 1)))
        assertNull(DebtCalculator.payoffDate(open))
    }

    @Test
    fun `月付金不夠付利息時算不出還清日`() {
        val short = loan.copy(principal = 100_000L, annualRatePpm = 120_000L, termMonths = null, monthlyPayment = 500L)
        assertNull(DebtCalculator.payoffDate(short))
    }

    @Test
    fun `質押：還欠的是借款加累計利息，每月利息只是估計`() {
        assertEquals(0L, DebtCalculator.remainingBalance(pledge, LocalDate(2026, 10, 31)))
        assertEquals(500_000L, DebtCalculator.remainingBalance(pledge, LocalDate(2026, 11, 1)))
        // 30 天：500,000 × 3.98% ÷ 365 × 30 = 1,635.6
        assertEquals(501_636L, DebtCalculator.remainingBalance(pledge, LocalDate(2026, 12, 1)))
        // 500,000 × 3.98% ÷ 12 = 1,658.33
        assertEquals(1_658L, DebtCalculator.pledgeMonthlyInterest(pledge, LocalDate(2026, 12, 1)))
        assertNull(DebtCalculator.monthlyPayment(pledge))
        assertNull(DebtCalculator.payoffDate(pledge))
    }

    @Test
    fun `質押維持率`() {
        assertEquals(150.0, DebtCalculator.pledgeMaintenancePercent(pledge, 150.0)!!, 1e-9)
        assertNull(DebtCalculator.pledgeMaintenancePercent(pledge, null))
        assertNull(DebtCalculator.pledgeMaintenancePercent(pledge.copy(pledgedShares = null), 150.0))
        assertNull(DebtCalculator.pledgeMaintenancePercent(loan, 150.0))
    }

    @Test
    fun `合計與這個月要付，還清或還沒開始的不算`() {
        val day = LocalDate(2026, 12, 18)
        val notYet = loan.copy(startDate = LocalDate(2027, 1, 1))
        val paidOff = loan.copy(startDate = LocalDate(2010, 1, 1))
        val records = listOf(loan, pledge, notYet, paidOff)
        assertEquals(
            // 質押 11/1 到 12/18 是 47 天的利息 2,562
            DebtCalculator.remainingBalance(loan, day) + 500_000L + 2_562L,
            DebtCalculator.totalDebt(records, day)
        )
        assertEquals(3_883L + 1_658L, DebtCalculator.monthlyOutflow(records, day))
    }
}
