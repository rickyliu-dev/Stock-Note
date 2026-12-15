package com.example.stock.core.domain.dividend

import com.example.stock.core.domain.dividend.model.DividendHolding
import com.example.stock.core.domain.dividend.model.DividendRecord
import com.example.stock.core.domain.dividend.model.DividendReminderKind
import com.example.stock.core.domain.dividend.model.DividendReminderSettings
import com.example.stock.core.domain.dividend.model.ExDividendEvent
import com.example.stock.core.domain.dividend.model.SpotDividendReminder
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2026-12-15 現貨配息提醒（Basic、Pro 共用）：快除息、已除息待記股息，以及設定的開關 */
class SpotDividendReminderCalculatorTest {

    private val today = LocalDate(2026, 12, 15)
    private val event = ExDividendEvent("0050", "元大台灣50", LocalDate(2026, 12, 18), BigDecimal("0.6"))
    private val holding = DividendHolding(symbol = "0050.TW", shares = BigDecimal("2000"))

    private fun reminders(
        events: List<ExDividendEvent> = listOf(event),
        holdings: List<DividendHolding> = listOf(holding),
        records: List<DividendRecord> = emptyList(),
        settings: DividendReminderSettings = DividendReminderSettings(),
        dismissed: Set<String> = emptySet(),
        on: LocalDate = today
    ) = SpotDividendReminderCalculator.reminders(events, holdings, records, settings, dismissed, on)

    @Test
    fun `三天後除息 有持股 提醒預估股息`() {
        val reminder = reminders().single()
        assertEquals(DividendReminderKind.UPCOMING, reminder.kind)
        assertEquals(1_200L, reminder.estimatedCash)
        assertEquals("0050", reminder.event.code)
    }

    @Test
    fun `同一檔在不同帳戶 股數加總`() {
        val holdings = listOf(holding, DividendHolding("0050", BigDecimal("1000")))
        assertEquals(1_800L, reminders(holdings = holdings).single().estimatedCash)
    }

    @Test
    fun `沒持股 不提醒`() {
        assertTrue(reminders(holdings = emptyList()).isEmpty())
    }

    @Test
    fun `已除息 還沒記股息 提醒記帳 記過就不再提醒`() {
        val after = LocalDate(2027, 1, 12)
        assertEquals(DividendReminderKind.RECORD, reminders(on = after).single().kind)
        val records = listOf(DividendRecord("0050.TW", LocalDate(2027, 1, 10)))
        assertTrue(reminders(records = records, on = after).isEmpty())
    }

    @Test
    fun `除息日以前記的股息 不算這一次`() {
        val records = listOf(DividendRecord("0050", LocalDate(2026, 7, 20)))
        assertEquals(1, reminders(records = records, on = LocalDate(2027, 1, 12)).size)
    }

    @Test
    fun `總開關關掉 什麼都不提醒`() {
        assertTrue(reminders(settings = DividendReminderSettings(enabled = false)).isEmpty())
        assertTrue(reminders(settings = DividendReminderSettings(enabled = false), on = LocalDate(2027, 1, 5)).isEmpty())
    }

    @Test
    fun `只關掉快除息 已除息照樣提醒`() {
        val settings = DividendReminderSettings(upcoming = false)
        assertTrue(reminders(settings = settings).isEmpty())
        assertEquals(1, reminders(settings = settings, on = LocalDate(2027, 1, 5)).size)
    }

    @Test
    fun `只關掉記股息 快除息照樣提醒`() {
        val settings = DividendReminderSettings(record = false)
        assertEquals(1, reminders(settings = settings).size)
        assertTrue(reminders(settings = settings, on = LocalDate(2027, 1, 5)).isEmpty())
    }

    @Test
    fun `按過不用再提醒 就不顯示`() {
        val key = SpotDividendReminder.keyOf(DividendReminderKind.UPCOMING, "0050", event.exDate)
        assertTrue(reminders(dismissed = setOf(key)).isEmpty())
    }

    @Test
    fun `太久以後或太久以前的除息 不提醒`() {
        assertNull(SpotDividendReminderCalculator.kindOf(LocalDate(2027, 2, 1), today))
        assertNull(SpotDividendReminderCalculator.kindOf(LocalDate(2026, 9, 1), today))
        assertTrue(reminders(events = listOf(event.copy(exDate = LocalDate(2027, 2, 1)))).isEmpty())
    }
}
