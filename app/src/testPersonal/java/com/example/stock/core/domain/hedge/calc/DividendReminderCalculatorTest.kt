package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.DividendReminder
import com.example.stock.core.domain.hedge.model.DividendReminderKind
import com.example.stock.core.domain.hedge.model.ExDividendEvent
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.SpotDividendRecord
import com.example.stock.core.domain.hedge.model.SpotHolding
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 2026-12-15 配息提醒：快除息、已除息待記股息，和 SRF 空單除息扣款 */
class DividendReminderCalculatorTest {

    private val today = LocalDate(2026, 12, 15)
    private val event = ExDividendEvent("0050", "元大台灣50", LocalDate(2026, 12, 18), BigDecimal("0.6"))
    private val holding = SpotHolding(accountId = 1L, symbol = "0050.TW", shares = BigDecimal("2000"), price = BigDecimal("60"))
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
        holdings: List<SpotHolding> = listOf(holding),
        records: List<SpotDividendRecord> = emptyList(),
        positions: List<FuturesPosition> = emptyList(),
        dismissed: Set<String> = emptySet(),
        on: LocalDate = today
    ) = DividendReminderCalculator.reminders(events, holdings, records, positions, FuturesContractSpec.DEFAULTS, dismissed, on)

    @Test
    fun `三天後除息 有持股 提醒預估股息`() {
        val list = reminders()
        assertEquals(1, list.size)
        assertEquals(DividendReminderKind.UPCOMING, list[0].kind)
        assertEquals(1_200L, list[0].estimatedCash)
        assertEquals("0050", list[0].event.code)
    }

    @Test
    fun `快除息 SRF 空單 算出會被扣的錢`() {
        val impact = reminders(positions = listOf(srfShort)).single().futures.single()
        assertEquals("SRF", impact.contractCode)
        assertEquals(2L, impact.lots)
        assertEquals(1_200L, impact.amount)
    }

    @Test
    fun `沒持股也沒期貨 不提醒`() {
        assertTrue(reminders(holdings = emptyList()).isEmpty())
    }

    @Test
    fun `已除息 還沒記股息 提醒記帳`() {
        val list = reminders(on = LocalDate(2027, 1, 5))
        assertEquals(DividendReminderKind.RECORD, list.single().kind)
    }

    @Test
    fun `已除息 除息日之後記過股息 不再提醒`() {
        val records = listOf(SpotDividendRecord("0050", LocalDate(2027, 1, 10)))
        assertTrue(reminders(records = records, on = LocalDate(2027, 1, 12)).isEmpty())
    }

    @Test
    fun `已除息 期貨空單還沒填除息扣款 提醒 填了就不提醒期貨`() {
        val after = LocalDate(2027, 1, 12)
        val records = listOf(SpotDividendRecord("0050", LocalDate(2027, 1, 10)))
        assertEquals(1, reminders(records = records, positions = listOf(srfShort), on = after).single().futures.size)
        val filled = srfShort.copy(dividendAdjustment = 1_200L)
        assertTrue(reminders(records = records, positions = listOf(filled), on = after).isEmpty())
    }

    @Test
    fun `按過不用再提醒 就不顯示`() {
        val key = DividendReminder.keyOf(DividendReminderKind.UPCOMING, "0050", event.exDate)
        assertTrue(reminders(dismissed = setOf(key)).isEmpty())
    }

    @Test
    fun `太久以後的除息 先不提醒`() {
        val later = event.copy(exDate = LocalDate(2027, 2, 1))
        assertTrue(reminders(events = listOf(later)).isEmpty())
    }
}
