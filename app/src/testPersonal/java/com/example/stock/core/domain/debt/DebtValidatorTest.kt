package com.example.stock.core.domain.debt

import com.example.stock.core.domain.hedge.model.HedgeInputException
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class DebtValidatorTest {

    private val base = DebtRecord(
        type = DebtType.PLEDGE,
        name = "  元大質押 ",
        principal = 500_000L,
        annualRatePpm = 39_800L,
        startDate = LocalDate(2026, 11, 1),
        termMonths = 12,
        monthlyPayment = 100L,
        pledgedSymbol = " 0050 ",
        pledgedShares = 5_000L,
        pledgeCompanyId = 1L
    )

    @Test
    fun `質押：清掉貸款欄位，代號去空白`() {
        val result = DebtValidator.normalize(base)
        assertEquals("元大質押", result.name)
        assertEquals("0050", result.pledgedSymbol)
        assertNull(result.termMonths)
        assertNull(result.monthlyPayment)
    }

    @Test
    fun `貸款：清掉質押欄位`() {
        val result = DebtValidator.normalize(base.copy(type = DebtType.LOAN))
        assertNull(result.pledgedSymbol)
        assertNull(result.pledgedShares)
        assertEquals(12, result.termMonths)
        assertNull(result.pledgeCompanyId)
    }

    @Test
    fun `質押一定要選公司，名稱由公司帶入所以可以空白`() {
        assertThrows(HedgeInputException::class.java) { DebtValidator.normalize(base.copy(pledgeCompanyId = null)) }
        assertEquals(1L, DebtValidator.normalize(base.copy(name = "")).pledgeCompanyId)
    }

    @Test
    fun `名稱、金額、利率、期數要合理`() {
        assertThrows(HedgeInputException::class.java) {
            DebtValidator.normalize(base.copy(type = DebtType.LOAN, name = " "))
        }
        assertThrows(HedgeInputException::class.java) { DebtValidator.normalize(base.copy(principal = -1L)) }
        assertThrows(HedgeInputException::class.java) {
            DebtValidator.normalize(base.copy(type = DebtType.LOAN, principal = 0L))
        }
        assertThrows(HedgeInputException::class.java) { DebtValidator.normalize(base.copy(annualRatePpm = 1_000_100L)) }
        assertThrows(HedgeInputException::class.java) {
            DebtValidator.normalize(base.copy(type = DebtType.LOAN, termMonths = 0))
        }
        assertThrows(HedgeInputException::class.java) {
            DebtValidator.normalize(base.copy(type = DebtType.LOAN, monthlyPayment = 0L))
        }
    }

    @Test
    fun `質押可以沒有借款（只補擔保品）：股票一定要填，利率清成 0`() {
        val collateral = DebtValidator.normalize(base.copy(principal = 0L))
        assertEquals(true, collateral.isCollateralOnly)
        assertEquals(0L, collateral.annualRatePpm)
        assertEquals(5_000L, collateral.pledgedShares)
        assertThrows(HedgeInputException::class.java) {
            DebtValidator.normalize(base.copy(principal = 0L, pledgedSymbol = null, pledgedShares = null))
        }
        assertEquals(39_800L, DebtValidator.normalize(base).annualRatePpm)
    }

    @Test
    fun `質押：利率調整不留月付金，還款再借照日期排、不能早於借款日`() {
        val change = RateChange(LocalDate(2027, 1, 1), 41_000L, monthlyPayment = 3_000L)
        val later = PrincipalChange(LocalDate(2027, 3, 1), 400_000L)
        val earlier = PrincipalChange(LocalDate(2027, 2, 1), 500_000L)
        val result = DebtValidator.normalize(base.copy(rateChanges = listOf(change), principalChanges = listOf(later, earlier)))
        assertEquals(listOf(change.copy(monthlyPayment = null)), result.rateChanges)
        assertEquals(listOf(earlier, later), result.principalChanges)
        assertThrows(HedgeInputException::class.java) {
            DebtValidator.normalize(base.copy(principalChanges = listOf(PrincipalChange(LocalDate(2026, 10, 31), 1L))))
        }
        assertEquals(emptyList<Any>(), DebtValidator.normalize(base.copy(type = DebtType.LOAN, principalChanges = listOf(later))).principalChanges)
    }

    @Test
    fun `質押代號和股數要一起填`() {
        assertThrows(HedgeInputException::class.java) { DebtValidator.normalize(base.copy(pledgedShares = null)) }
        val none = DebtValidator.normalize(base.copy(pledgedSymbol = "", pledgedShares = null))
        assertNull(none.pledgedSymbol)
    }

    @Test
    fun `利率 0 可以（向親友借）`() {
        assertEquals(0L, DebtValidator.normalize(base.copy(type = DebtType.LOAN, annualRatePpm = 0L)).annualRatePpm)
    }

    @Test
    fun `貸款利率調整照生效日排，生效日要在撥款日之後、不能同一天兩筆`() {
        val loan = base.copy(type = DebtType.LOAN, pledgedSymbol = null, pledgedShares = null)
        val later = RateChange(LocalDate(2027, 6, 1), 150L)
        val earlier = RateChange(LocalDate(2027, 1, 1), 120L, monthlyPayment = 3_000L)
        assertEquals(listOf(earlier, later), DebtValidator.normalize(loan.copy(rateChanges = listOf(later, earlier))).rateChanges)
        assertThrows(HedgeInputException::class.java) {
            DebtValidator.normalize(loan.copy(rateChanges = listOf(RateChange(LocalDate(2026, 11, 1), 120L))))
        }
        assertThrows(HedgeInputException::class.java) {
            DebtValidator.normalize(loan.copy(rateChanges = listOf(later, later.copy(annualRatePpm = 20_000L))))
        }
        assertThrows(HedgeInputException::class.java) {
            DebtValidator.normalize(loan.copy(rateChanges = listOf(later.copy(annualRatePpm = 1_000_100L))))
        }
        assertThrows(HedgeInputException::class.java) {
            DebtValidator.normalize(loan.copy(rateChanges = listOf(later.copy(monthlyPayment = 0L))))
        }
    }

    @Test
    fun `只補擔保品、沒借過的不留利率調整`() {
        val result = DebtValidator.normalize(base.copy(principal = 0L, rateChanges = listOf(RateChange(LocalDate(2027, 1, 1), 300L))))
        assertEquals(emptyList<RateChange>(), result.rateChanges)
    }

    @Test
    fun `剩餘本金校正照日期排，不能早於撥款日、不能是負的、不能同一天兩筆`() {
        val loan = base.copy(type = DebtType.LOAN, pledgedSymbol = null, pledgedShares = null)
        val later = BalanceCorrection(LocalDate(2027, 1, 30), 140_000L)
        val earlier = BalanceCorrection(LocalDate(2026, 12, 22), 147_117L)
        assertEquals(
            listOf(earlier, later),
            DebtValidator.normalize(loan.copy(balanceCorrections = listOf(later, earlier))).balanceCorrections
        )
        // 撥款日當天可以
        DebtValidator.normalize(loan.copy(balanceCorrections = listOf(BalanceCorrection(LocalDate(2026, 11, 1), 500_000L))))
        assertThrows(HedgeInputException::class.java) {
            DebtValidator.normalize(loan.copy(balanceCorrections = listOf(BalanceCorrection(LocalDate(2026, 10, 31), 1L))))
        }
        assertThrows(HedgeInputException::class.java) {
            DebtValidator.normalize(loan.copy(balanceCorrections = listOf(later.copy(balance = -1L))))
        }
        assertThrows(HedgeInputException::class.java) {
            DebtValidator.normalize(loan.copy(balanceCorrections = listOf(later, later.copy(balance = 1L))))
        }
        // 質押記的是未付利息，一樣留著
        assertEquals(
            listOf(later),
            DebtValidator.normalize(base.copy(balanceCorrections = listOf(later))).balanceCorrections
        )
    }
}
