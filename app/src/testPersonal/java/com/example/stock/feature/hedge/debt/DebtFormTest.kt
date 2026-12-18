package com.example.stock.feature.hedge.debt

import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.hedge.model.HedgeInputException
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class DebtFormTest {

    private val day = LocalDate(2026, 12, 18)

    @Test
    fun `貸款：利率轉 bp，選填欄位留空是 null`() {
        val form = DebtForm(
            type = DebtType.LOAN,
            name = "學貸",
            principalText = "400,000",
            rateText = "1.775",
            startDate = day,
            termText = "",
            paymentText = ""
        )
        // 最多兩位小數
        assertThrows(HedgeInputException::class.java) { form.parse() }
        val record = form.copy(rateText = "1.78", termText = "96").parse(id = 7L)
        assertEquals(7L, record.id)
        assertEquals(400_000L, record.principal)
        assertEquals(178L, record.annualRateBp)
        assertEquals(96, record.termMonths)
        assertNull(record.monthlyPayment)
    }

    @Test
    fun `質押不讀貸款欄位，貸款不讀質押欄位`() {
        val form = DebtForm(
            type = DebtType.PLEDGE,
            name = "質押",
            principalText = "500000",
            rateText = "3.98",
            startDate = day,
            termText = "abc",
            symbolText = "0050",
            sharesText = "5000"
        )
        val pledge = form.parse()
        assertNull(pledge.termMonths)
        assertEquals(5_000L, pledge.pledgedShares)

        val loan = form.copy(type = DebtType.LOAN, termText = "84", sharesText = "xyz").parse()
        assertNull(loan.pledgedShares)
        assertEquals(84, loan.termMonths)
    }

    @Test
    fun `來回轉換不變`() {
        val record = DebtForm(
            type = DebtType.LOAN,
            name = "信貸",
            principalText = "300000",
            rateText = "2.4",
            startDate = day,
            termText = "84",
            paymentText = "3900",
            note = "台新"
        ).parse(id = 3L)
        assertEquals(record, DebtForm.from(record).parse(id = 3L))
    }
}
