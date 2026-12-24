package com.example.stock.core.domain.debt

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 質押每日計息（2026-12-24）；數字都是編的：100,000 元、3.65% 一天剛好 10 元 */
class PledgeCalculatorTest {

    private val start = LocalDate(2026, 6, 1)
    private val pledge = DebtRecord(
        id = 1L,
        type = DebtType.PLEDGE,
        name = "測試證金",
        principal = 100_000L,
        annualRatePpm = 36_500L,
        startDate = start,
        pledgeCompanyId = 1L
    )

    private fun DebtRecord.interestOn(year: Int, month: Int, day: Int) =
        PledgeCalculator.statusOn(this, LocalDate(year, month, day)).accruedInterest

    @Test
    fun `借款日當天是 0，隔天一天的利息，每天累計`() {
        assertEquals(0L, pledge.interestOn(2026, 6, 1))
        assertEquals(10L, pledge.interestOn(2026, 6, 2))
        assertEquals(300L, pledge.interestOn(2026, 7, 1))
        assertEquals(3_650L, pledge.interestOn(2027, 6, 1))
        assertEquals(100_300L, PledgeCalculator.statusOn(pledge, LocalDate(2026, 7, 1)).owed)
    }

    @Test
    fun `借款日之前沒有借款也沒有利息`() {
        val before = PledgeCalculator.statusOn(pledge, LocalDate(2026, 5, 31))
        assertEquals(0L, before.owed)
        assertEquals(0L, DebtCalculator.totalDebt(listOf(pledge), LocalDate(2026, 5, 31)))
    }

    @Test
    fun `閏年也除以 365：2028 年 2 月有 29 天`() {
        val leap = pledge.copy(startDate = LocalDate(2028, 2, 1))
        assertEquals(290L, leap.interestOn(2028, 3, 1))
    }

    @Test
    fun `利率調整從生效日起用新的，之前的不重算`() {
        val changed = pledge.copy(rateChanges = listOf(RateChange(LocalDate(2026, 6, 11), 73_000L)))
        assertEquals(90L, changed.interestOn(2026, 6, 10))
        assertEquals(100L, changed.interestOn(2026, 6, 11))
        // 10 天 × 10 ＋ 5 天 × 20
        assertEquals(200L, changed.interestOn(2026, 6, 16))
        val status = PledgeCalculator.statusOn(changed, LocalDate(2026, 6, 10))
        assertEquals(36_500L, status.annualRatePpm)
        assertNull(status.lastRateChange)
        assertEquals(73_000L, PledgeCalculator.rateOn(changed, LocalDate(2026, 6, 11)))
        assertEquals(608L, DebtCalculator.pledgeMonthlyInterest(changed, LocalDate(2026, 7, 1)))
    }

    @Test
    fun `未付利息校正：那天換成券商的數字，接著累計；之前的日子不變`() {
        val paid = pledge.copy(balanceCorrections = listOf(BalanceCorrection(LocalDate(2026, 6, 21), 0L)))
        assertEquals(190L, paid.interestOn(2026, 6, 20))
        assertEquals(0L, paid.interestOn(2026, 6, 21))
        assertEquals(100L, paid.interestOn(2026, 7, 1))
        val adjusted = paid.copy(balanceCorrections = paid.balanceCorrections + BalanceCorrection(LocalDate(2026, 7, 1), 95L))
        assertEquals(105L, adjusted.interestOn(2026, 7, 2))
        // 還沒到的校正先不算
        assertEquals(100L, paid.copy(balanceCorrections = paid.balanceCorrections + BalanceCorrection(LocalDate(2027, 1, 1), 5L)).interestOn(2026, 7, 1))
    }

    @Test
    fun `同一天調利率又校正：從校正的數字用新利率累計`() {
        val day = LocalDate(2026, 6, 11)
        val both = pledge.copy(rateChanges = listOf(RateChange(day, 73_000L)), balanceCorrections = listOf(BalanceCorrection(day, 50L)))
        assertEquals(50L, both.interestOn(2026, 6, 11))
        assertEquals(70L, both.interestOn(2026, 6, 12))
    }

    @Test
    fun `還一部分、再借：之前的利息照舊，之後用新的金額`() {
        // 6/1 借 100,000，6/11 還到 50,000，6/21 再借到 200,000
        val changed = pledge.copy(
            principal = 200_000L,
            principalChanges = listOf(PrincipalChange(LocalDate(2026, 6, 11), 100_000L), PrincipalChange(LocalDate(2026, 6, 21), 50_000L))
        )
        assertEquals(100L, changed.interestOn(2026, 6, 11))
        assertEquals(150L, changed.interestOn(2026, 6, 21))
        assertEquals(350L, changed.interestOn(2026, 7, 1))
        assertEquals(100_000L, PledgeCalculator.principalOn(changed, LocalDate(2026, 6, 10)))
        assertEquals(50_000L, PledgeCalculator.principalOn(changed, LocalDate(2026, 6, 11)))
        assertEquals(200_000L, PledgeCalculator.principalOn(changed, LocalDate(2026, 6, 21)))
        // 過去某天的負債（手動紀錄負債空白時用）照那天的金額
        assertEquals(100_050L, DebtCalculator.totalDebt(listOf(changed), LocalDate(2026, 6, 6)))
    }

    @Test
    fun `只補擔保品沒有利息；借款還清後沒繳的利息留著、不再增加`() {
        assertEquals(0L, PledgeCalculator.statusOn(pledge.copy(principal = 0L, annualRatePpm = 0L), LocalDate(2027, 1, 1)).owed)
        val repaid = pledge.copy(principal = 0L, principalChanges = listOf(PrincipalChange(LocalDate(2026, 6, 11), 100_000L)))
        assertEquals(100L, repaid.interestOn(2027, 6, 11))
        assertEquals(0L, DebtCalculator.monthlyOutflow(listOf(repaid), LocalDate(2027, 1, 1)))
    }

    @Test
    fun `原本只補擔保品，後來才借：從借的那天起算`() {
        val later = pledge.copy(principalChanges = listOf(PrincipalChange(LocalDate(2026, 7, 1), 0L)))
        assertEquals(0L, later.interestOn(2026, 7, 1))
        assertEquals(50L, later.interestOn(2026, 7, 6))
    }
}
