package com.example.stock.feature.hedge.common

import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.SaverScope
import com.example.stock.core.domain.debt.BalanceCorrection
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.debt.InterestMethod
import com.example.stock.core.domain.debt.RateChange
import com.example.stock.core.ui.component.LocalDateSaver
import com.example.stock.core.ui.component.jsonSaver
import com.example.stock.feature.hedge.debt.CorrectionForm
import com.example.stock.feature.hedge.debt.DebtForm
import com.example.stock.feature.hedge.debt.RateChangeForm
import com.example.stock.feature.hedge.futures.FeeTaxField
import com.example.stock.feature.hedge.futures.FuturesPositionForm
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 對話框填到一半、App 在背景被系統收掉時要存的內容（2026-12-23）：存了再讀回來要一模一樣 */
class InputFormSaveTest {

    private fun <T, S : Any> roundTrip(saver: Saver<T, S>, value: T): T? {
        val saved = with(saver) { SaverScope { true }.save(value) }
        return saver.restore(checkNotNull(saved))
    }

    @Test
    fun `日期`() {
        val date = LocalDate(2026, 2, 28)
        assertEquals(date, roundTrip(LocalDateSaver, date))
    }

    @Test
    fun `貸款表單 連還沒按加入的利率調整和本金校正`() {
        val form = DebtForm(
            type = DebtType.LOAN,
            name = "測試貸款",
            principalText = "100000",
            rateText = "2.5",
            startDate = LocalDate(2026, 1, 15),
            termText = "24",
            note = "第一行\n第二行",
            rateChanges = listOf(RateChange(LocalDate(2026, 6, 1), 20_000L, 4_500L)),
            balanceCorrections = listOf(BalanceCorrection(LocalDate(2026, 7, 15), 70_000L)),
            interestMethod = InterestMethod.ACTUAL_DAYS,
            rateChangeDraft = RateChangeForm(LocalDate(2027, 1, 1), rateText = "2."),
            correctionDraft = CorrectionForm(LocalDate(2026, 12, 15), balanceText = "50")
        )
        assertEquals(form, roundTrip(jsonSaver<DebtForm>(), form))
    }

    @Test
    fun `期貨部位表單 記得手續費是自己改過的`() {
        val form = FuturesPositionForm(
            contractCode = "TMF",
            contractMonth = "202701",
            lotsText = "2",
            openDate = LocalDate(2026, 12, 1),
            openFee = FeeTaxField("40", edited = true)
        )
        assertEquals(form, roundTrip(jsonSaver<FuturesPositionForm>(), form))
    }

    @Test
    fun `沒有打開對話框時存 null 讀回來也是 null`() {
        assertNull(roundTrip(jsonSaver<FuturesPositionForm?>(), null))
    }
}
