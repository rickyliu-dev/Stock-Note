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
        pledgedShares = 5_000L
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
    }

    @Test
    fun `名稱、金額、利率、期數要合理`() {
        assertThrows(HedgeInputException::class.java) { DebtValidator.normalize(base.copy(name = " ")) }
        assertThrows(HedgeInputException::class.java) { DebtValidator.normalize(base.copy(principal = 0L)) }
        assertThrows(HedgeInputException::class.java) { DebtValidator.normalize(base.copy(annualRatePpm = 1_000_100L)) }
        assertThrows(HedgeInputException::class.java) {
            DebtValidator.normalize(base.copy(type = DebtType.LOAN, termMonths = 0))
        }
        assertThrows(HedgeInputException::class.java) {
            DebtValidator.normalize(base.copy(type = DebtType.LOAN, monthlyPayment = 0L))
        }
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
    fun `質押不留利率調整`() {
        val result = DebtValidator.normalize(base.copy(rateChanges = listOf(RateChange(LocalDate(2027, 1, 1), 300L))))
        assertEquals(emptyList<RateChange>(), result.rateChanges)
    }
}
