package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.dividend.model.DividendReminderKind
import com.example.stock.core.domain.dividend.model.DividendReminderSettings
import com.example.stock.core.domain.dividend.model.ExDividendEvent
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesDividendReminder
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesSide
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2026-12-15 期貨部位除息提醒：SRF 空單除息扣款；現貨的配息提醒在核心另外測 */
class FuturesDividendReminderCalculatorTest {

    private val today = LocalDate(2026, 12, 15)
    private val event = ExDividendEvent("0050", "元大台灣50", LocalDate(2026, 12, 18), BigDecimal("0.6"))
    private val srfShort = FuturesPosition(
        id = 1L,
        contractCode = "SRF",
        contractMonth = "202601",
        side = FuturesSide.SHORT,
        lots = 2L,
        openDate = LocalDate(2026, 12, 1),
        openPriceTimes100 = 6_000L
    )

    private fun reminders(
        events: List<ExDividendEvent> = listOf(event),
        positions: List<FuturesPosition> = listOf(srfShort),
        settings: DividendReminderSettings = DividendReminderSettings(),
        dismissed: Set<String> = emptySet(),
        on: LocalDate = today
    ) = FuturesDividendReminderCalculator.reminders(events, positions, FuturesContractSpec.DEFAULTS, settings, dismissed, on)

    @Test
    fun `快除息 SRF 空單 算出會被扣的錢`() {
        val reminder = reminders().single()
        assertEquals(DividendReminderKind.UPCOMING, reminder.kind)
        val impact = reminder.futures.single()
        assertEquals("SRF", impact.contractCode)
        assertEquals(2L, impact.lots)
        assertEquals(1_200L, impact.amount)
    }

    @Test
    fun `沒有股票期貨部位 不提醒`() {
        assertTrue(reminders(positions = emptyList()).isEmpty())
    }

    @Test
    fun `已除息 還沒填除息扣款 提醒 填了就不提醒`() {
        val after = LocalDate(2027, 1, 12)
        assertEquals(DividendReminderKind.RECORD, reminders(on = after).single().kind)
        val filled = srfShort.copy(dividendAdjustment = 1_200L)
        assertTrue(reminders(positions = listOf(filled), on = after).isEmpty())
    }

    @Test
    fun `設定關掉期貨部位除息扣款 或關掉總開關 不提醒`() {
        assertTrue(reminders(settings = DividendReminderSettings(futures = false)).isEmpty())
        assertTrue(reminders(settings = DividendReminderSettings(enabled = false)).isEmpty())
    }

    @Test
    fun `只關掉現貨的種類 期貨照樣提醒`() {
        val settings = DividendReminderSettings(upcoming = false, record = false)
        assertEquals(1, reminders(settings = settings).size)
    }

    @Test
    fun `按過不用再提醒 就不顯示 和現貨的 key 分開`() {
        val key = FuturesDividendReminder.keyOf(DividendReminderKind.UPCOMING, "0050", event.exDate)
        assertTrue(reminders(dismissed = setOf(key)).isEmpty())
        assertEquals(1, reminders(dismissed = setOf("UPCOMING:0050:${event.exDate}")).size)
    }

    @Test
    fun `太久以後的除息 先不提醒`() {
        val later = event.copy(exDate = LocalDate(2027, 2, 1))
        assertTrue(reminders(events = listOf(later)).isEmpty())
    }
}
