package com.example.stock.feature.hedge.debt

import com.example.stock.core.domain.debt.BalanceCorrection
import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.debt.DebtValidator
import com.example.stock.core.domain.debt.InterestMethod
import com.example.stock.core.domain.debt.PledgeCalculator
import com.example.stock.core.domain.debt.PledgeCompany
import com.example.stock.core.domain.debt.PrincipalChange
import com.example.stock.core.domain.debt.RateChange
import com.example.stock.core.domain.hedge.model.HedgeInputException
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class DebtFormTest {

    private val day = LocalDate(2026, 12, 18)

    @Test
    fun `貸款：利率轉 ppm（可以填到三位小數），選填欄位留空是 null`() {
        val form = DebtForm(
            type = DebtType.LOAN,
            name = "學貸",
            principalText = "400,000",
            rateText = "1.77525",
            startDate = day,
            termText = "",
            paymentText = ""
        )
        // 最多四位小數
        assertThrows(HedgeInputException::class.java) { form.parse() }
        assertEquals(7_750L, form.copy(rateText = "0.775").parse().annualRatePpm)
        assertEquals(7_755L, form.copy(rateText = "0.7755").parse().annualRatePpm)
        val record = form.copy(rateText = "1.78", termText = "96").parse(id = 7L)
        assertEquals(7L, record.id)
        assertEquals(400_000L, record.principal)
        assertEquals(17_800L, record.annualRatePpm)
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
            sharesText = "5000",
            companyId = 7L
        )
        val pledge = form.parse()
        assertEquals(7L, pledge.pledgeCompanyId)
        assertNull(pledge.termMonths)
        assertEquals(5_000L, pledge.pledgedShares)

        val loan = form.copy(type = DebtType.LOAN, termText = "84", sharesText = "xyz").parse()
        assertNull(loan.pledgedShares)
        assertNull(loan.pledgeCompanyId)
        assertEquals(84, loan.termMonths)
    }

    @Test
    fun `新增質押選公司會帶入預設年利率，自己填過的不動`() {
        val a = PledgeCompany(1L, "甲", defaultRatePpm = 31_250L)
        val b = PledgeCompany(2L, "乙", defaultRatePpm = 30_000L)
        val noDefault = PledgeCompany(3L, "丙")
        val form = DebtForm.emptyPledge(a, day)
        assertEquals(DebtType.PLEDGE, form.type)
        assertEquals(1L, form.companyId)
        assertEquals("3.125", form.rateText)

        // 沒改過：換公司就換成那家的，那家沒設就清空
        assertEquals("3", form.withCompany(b, a, isNew = true).rateText)
        assertEquals("", form.withCompany(noDefault, a, isNew = true).rateText)
        // 改過：留著自己填的
        assertEquals("2.8", form.copy(rateText = "2.8").withCompany(b, a, isNew = true).rateText)
    }

    @Test
    fun `修改質押換公司：年利率不動，來回轉換不變`() {
        val record = DebtForm.emptyPledge(PledgeCompany(1L, "甲", defaultRatePpm = 31_250L), day)
            .copy(principalText = "100000").parse(id = 4L)
        val form = DebtForm.from(record)
        assertEquals(record, form.parse(id = 4L))
        val moved = form.withCompany(PledgeCompany(2L, "乙", defaultRatePpm = 30_000L), PledgeCompany(1L, "甲", defaultRatePpm = 31_250L), isNew = false)
        assertEquals(2L, moved.companyId)
        assertEquals("3.125", moved.rateText)
    }

    @Test
    fun `只補擔保品：不看借款和利率，填 0 也一樣，來回轉換不變`() {
        val company = PledgeCompany(1L, "甲", defaultRatePpm = 31_250L)
        val filled = DebtForm.emptyPledge(company, day).copy(symbolText = "0050", sharesText = "3000")
        val collateral = filled.withCollateralOnly(true, company).copy(principalText = "abc").parse(id = 6L)
        assertEquals(0L, collateral.principal)
        assertEquals(0L, collateral.annualRatePpm)
        assertEquals(3_000L, collateral.pledgedShares)
        assertEquals(collateral, filled.copy(principalText = "0", rateText = "").parse(id = 6L))

        val form = DebtForm.from(collateral)
        assertEquals(true, form.collateralOnly)
        assertEquals("", form.principalText)
        assertEquals(collateral, form.parse(id = 6L))
        // 之後又借款：帶入公司的預設利率，借款金額要自己填
        val borrowed = form.withCollateralOnly(false, company)
        assertEquals("3.125", borrowed.rateText)
        assertThrows(HedgeInputException::class.java) { borrowed.parse() }
        // 貸款不受影響
        assertEquals(50L, filled.copy(type = DebtType.LOAN, collateralOnly = true, principalText = "50").parse().principal)
    }

    private val savedPledge = DebtRecord(
        id = 9L,
        type = DebtType.PLEDGE,
        name = "",
        principal = 100_000L,
        annualRatePpm = 36_500L,
        startDate = LocalDate(2026, 6, 1),
        pledgedSymbol = "0050",
        pledgedShares = 1_000L,
        pledgeCompanyId = 1L
    )

    @Test
    fun `改質押借款金額：還款或再借會多記一筆，更正填錯的不記`() {
        val today = LocalDate(2026, 12, 24)
        val form = DebtForm.from(savedPledge)
        assertEquals(false, form.principalEdited)
        assertEquals(savedPledge, form.parse(id = 9L, today = today))

        val repaid = form.copy(principalText = "60,000")
        assertEquals(true, repaid.principalEdited)
        assertEquals(listOf(PrincipalChange(today, 100_000L)), repaid.parse(9L, today).principalChanges)
        assertEquals(60_000L, repaid.parse(9L, today).principal)
        val chosen = LocalDate(2026, 12, 1)
        assertEquals(listOf(PrincipalChange(chosen, 100_000L)), repaid.copy(principalChangeDate = chosen).parse(9L, today).principalChanges)
        assertEquals(emptyList<Any>(), repaid.copy(principalIsFix = true).parse(9L, today).principalChanges)
        // 明天才還：到那天再改
        assertThrows(HedgeInputException::class.java) {
            repaid.copy(principalChangeDate = LocalDate(2026, 12, 25)).parse(9L, today)
        }
        // 借款日還沒到：直接改金額
        assertEquals(emptyList<Any>(), repaid.parse(9L, LocalDate(2026, 5, 1)).principalChanges)
    }

    @Test
    fun `質押再改一次金額：不能早於上一次，同一天改兩次只留最早的金額`() {
        val today = LocalDate(2026, 12, 24)
        val once = DebtForm.from(savedPledge).copy(principalText = "60000").parse(9L, today)
        val again = DebtForm.from(once).copy(principalText = "80000")
        assertEquals(listOf(PrincipalChange(today, 100_000L)), again.parse(9L, today).principalChanges)
        assertThrows(HedgeInputException::class.java) {
            again.copy(principalChangeDate = LocalDate(2026, 12, 1)).parse(9L, today)
        }
        val nextWeek = LocalDate(2026, 12, 31)
        assertEquals(
            listOf(PrincipalChange(today, 100_000L), PrincipalChange(nextWeek, 60_000L)),
            again.parse(9L, nextWeek).principalChanges
        )
    }

    @Test
    fun `借款還清改成只補擔保品：留著原本的利率和還沒繳的利息`() {
        val today = LocalDate(2026, 12, 24)
        val form = DebtForm.from(savedPledge).withCollateralOnly(true, null)
        assertEquals(true, form.principalEdited)
        assertEquals(true, form.hasPledgeInterest)
        val record = DebtValidator.normalize(form.parse(9L, today))
        assertEquals(0L, record.principal)
        assertEquals(36_500L, record.annualRatePpm)
        // 206 天 × 每天 10 元
        assertEquals(2_060L, PledgeCalculator.statusOn(record, LocalDate(2027, 3, 1)).accruedInterest)
        assertEquals(record, DebtForm.from(record).parse(9L, today))

        val paid = DebtForm.from(record).copy(correctionDraft = CorrectionForm(today, "0")).parse(9L, today)
        assertEquals(0L, PledgeCalculator.statusOn(paid, LocalDate(2027, 3, 1)).owed)
    }

    @Test
    fun `質押公司：預設年利率可以留空、最多四位小數，來回轉換不變`() {
        assertNull(PledgeCompanyForm(name = "甲").parse().defaultRatePpm)
        val company = PledgeCompanyForm(name = "甲", rateText = "3.1255").parse(id = 5L)
        assertEquals(31_255L, company.defaultRatePpm)
        assertEquals(company, PledgeCompanyForm.from(company).parse(id = 5L))
        assertThrows(HedgeInputException::class.java) { PledgeCompanyForm(name = "甲", rateText = "abc").parse() }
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

    @Test
    fun `利率調整：解析新利率和選填月付金，同一天的換成新的`() {
        val start = LocalDate(2025, 4, 30)
        val change = RateChangeForm(effectiveDate = LocalDate(2027, 1, 1), rateText = "0.9").parse(start)
        assertEquals(9_000L, change.annualRatePpm)
        assertEquals(8_250L, RateChangeForm(LocalDate(2027, 1, 1), rateText = "0.825").parse(start).annualRatePpm)
        assertNull(change.monthlyPayment)
        val withPayment = RateChangeForm(LocalDate(2027, 1, 1), rateText = "1", paymentText = "2,900").parse(start)
        assertEquals(2_900L, withPayment.monthlyPayment)
        // 生效日不能在撥款日當天或之前
        assertThrows(HedgeInputException::class.java) { RateChangeForm(start, rateText = "1").parse(start) }

        val earlier = RateChange(LocalDate(2026, 6, 1), 80L)
        assertEquals(listOf(earlier, withPayment), listOf(change, earlier).withRateChange(withPayment))
    }

    @Test
    fun `質押不帶利率調整，貸款會帶`() {
        val changes = listOf(RateChange(LocalDate(2027, 1, 1), 90L))
        val loan = DebtForm(
            type = DebtType.LOAN,
            name = "學貸",
            principalText = "147117",
            rateText = "0.78",
            startDate = LocalDate(2025, 4, 30),
            rateChanges = changes
        )
        assertEquals(changes, loan.parse().rateChanges)
        assertEquals(changes, DebtForm.from(loan.parse()).rateChanges)
        assertEquals(loan.parse().rateChanges, loan.withType(DebtType.PLEDGE).parse().rateChanges)
    }

    @Test
    fun `剩餘本金校正：解析金額，同一天的換成新的，貸款會帶、質押不帶`() {
        val start = LocalDate(2025, 4, 30)
        val correction = CorrectionForm(LocalDate(2026, 12, 22), balanceText = "147,117").parse(start)
        assertEquals(BalanceCorrection(LocalDate(2026, 12, 22), 147_117L), correction)
        assertThrows(HedgeInputException::class.java) { CorrectionForm(LocalDate(2025, 4, 29), "1").parse(start) }
        assertThrows(HedgeInputException::class.java) { CorrectionForm(LocalDate(2026, 12, 22), "").parse(start) }

        val replaced = listOf(correction).withCorrection(correction.copy(balance = 147_000L))
        assertEquals(listOf(correction.copy(balance = 147_000L)), replaced)

        val loan = DebtForm(
            type = DebtType.LOAN,
            name = "學貸",
            principalText = "201172",
            rateText = "1.78",
            startDate = start,
            balanceCorrections = listOf(correction)
        )
        assertEquals(listOf(correction), loan.parse().balanceCorrections)
        assertEquals(listOf(correction), DebtForm.from(loan.parse()).balanceCorrections)
        assertEquals(emptyList<Any>(), loan.withType(DebtType.PLEDGE).parse().balanceCorrections)
    }

    @Test
    fun `填了利率調整和本金校正但沒按加入：存檔時一起加入`() {
        val start = LocalDate(2026, 1, 15)
        val earlier = RateChange(LocalDate(2026, 6, 1), 20_000L)
        val loan = DebtForm(
            type = DebtType.LOAN,
            name = "測試貸款",
            principalText = "100000",
            rateText = "1.5",
            startDate = start,
            rateChanges = listOf(earlier),
            rateChangeDraft = RateChangeForm(LocalDate(2027, 1, 1), rateText = "2.5", paymentText = "3,000"),
            correctionDraft = CorrectionForm(LocalDate(2026, 12, 1), balanceText = "88,000")
        )

        val record = loan.parse()

        assertEquals(listOf(earlier, RateChange(LocalDate(2027, 1, 1), 25_000L, 3_000L)), record.rateChanges)
        assertEquals(listOf(BalanceCorrection(LocalDate(2026, 12, 1), 88_000L)), record.balanceCorrections)
        assertEquals(listOf(earlier), loan.withoutDrafts().parse().rateChanges)
        // 換成質押：校正的意思不一樣（剩餘本金 → 未付利息），不能帶過去
        val pledge = loan.withType(DebtType.PLEDGE).parse()
        assertEquals(2, pledge.rateChanges.size)
        assertEquals(emptyList<Any>(), pledge.balanceCorrections)
        // 只補擔保品、沒借過的不看利率和校正，填到一半也不擋
        val collateral = loan.copy(type = DebtType.PLEDGE, collateralOnly = true, correctionDraft = CorrectionForm(start, balanceText = "abc"))
        assertEquals(emptyList<Any>(), collateral.parse().rateChanges)
        assertEquals(emptyList<Any>(), collateral.parse().balanceCorrections)
    }

    @Test
    fun `沒按加入的那筆格式不對會擋下來，什麼都沒填就略過`() {
        val start = LocalDate(2026, 1, 15)
        val loan = DebtForm(
            type = DebtType.LOAN,
            name = "測試貸款",
            principalText = "100000",
            rateText = "1.5",
            startDate = start
        )
        val later = LocalDate(2026, 12, 1)
        // 只填了月付金、利率格式不對、日期早於撥款日、金額不是數字
        assertThrows(HedgeInputException::class.java) { loan.copy(rateChangeDraft = RateChangeForm(later, paymentText = "3000")).parse() }
        assertThrows(HedgeInputException::class.java) { loan.copy(rateChangeDraft = RateChangeForm(later, rateText = "abc")).parse() }
        assertThrows(HedgeInputException::class.java) { loan.copy(rateChangeDraft = RateChangeForm(start, rateText = "2")).parse() }
        assertThrows(HedgeInputException::class.java) { loan.copy(correctionDraft = CorrectionForm(later, balanceText = "8x")).parse() }

        val untouched = loan.copy(rateChangeDraft = RateChangeForm(later), correctionDraft = CorrectionForm(later)).parse()
        assertEquals(loan.parse(), untouched)
    }

    @Test
    fun `利息算法：貸款會帶，質押固定每月`() {
        val loan = DebtForm(
            type = DebtType.LOAN,
            name = "信貸",
            principalText = "300000",
            rateText = "2.4",
            startDate = day,
            interestMethod = InterestMethod.ACTUAL_DAYS
        )
        assertEquals(InterestMethod.ACTUAL_DAYS, loan.parse().interestMethod)
        assertEquals(InterestMethod.ACTUAL_DAYS, DebtForm.from(loan.parse()).interestMethod)
        assertEquals(InterestMethod.MONTHLY, loan.copy(type = DebtType.PLEDGE).parse().interestMethod)
    }
}
