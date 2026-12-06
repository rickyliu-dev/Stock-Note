package com.example.stock.core.domain.swing.calc

import com.example.stock.core.domain.swing.model.SwingQuarter
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SwingQuarterCalendarTest {

    @Test
    fun `日期對應到日曆季`() {
        assertEquals(SwingQuarter(2026, 1), SwingQuarterCalendar.quarterOf(LocalDate(2026, 3, 31)))
        assertEquals(SwingQuarter(2026, 2), SwingQuarterCalendar.quarterOf(LocalDate(2026, 4, 1)))
        assertEquals(SwingQuarter(2026, 4), SwingQuarterCalendar.quarterOf(LocalDate(2026, 12, 5)))
    }

    @Test
    fun `季的起訖日`() {
        assertEquals(LocalDate(2026, 7, 1), SwingQuarterCalendar.startDate(SwingQuarter(2026, 3)))
        assertEquals(LocalDate(2026, 9, 30), SwingQuarterCalendar.endDate(SwingQuarter(2026, 3)))
        assertEquals(LocalDate(2026, 12, 31), SwingQuarterCalendar.endDate(SwingQuarter(2026, 4)))
        assertEquals(LocalDate(2028, 3, 31), SwingQuarterCalendar.endDate(SwingQuarter(2028, 1)))
    }

    @Test
    fun `前後季跨年`() {
        assertEquals(SwingQuarter(2027, 1), SwingQuarterCalendar.next(SwingQuarter(2026, 4)))
        assertEquals(SwingQuarter(2026, 4), SwingQuarterCalendar.previous(SwingQuarter(2027, 1)))
    }

    @Test
    fun `已結算 Q3 今天在 Q4 時沒有到期的季`() {
        assertTrue(SwingQuarterCalendar.dueQuarters(SwingQuarter(2026, 3), LocalDate(2026, 12, 31)).isEmpty())
    }

    @Test
    fun `Q4 結束後的第一天 Q4 到期`() {
        assertEquals(
            listOf(SwingQuarter(2026, 4)),
            SwingQuarterCalendar.dueQuarters(SwingQuarter(2026, 3), LocalDate(2027, 1, 1))
        )
    }

    @Test
    fun `很久沒結算時由舊到新列出每一季`() {
        assertEquals(
            listOf(SwingQuarter(2026, 4), SwingQuarter(2027, 1), SwingQuarter(2027, 2)),
            SwingQuarterCalendar.dueQuarters(SwingQuarter(2026, 3), LocalDate(2027, 7, 15))
        )
    }

    @Test
    fun `還沒有任何結算紀錄時不詢問`() {
        assertTrue(SwingQuarterCalendar.dueQuarters(null, LocalDate(2027, 1, 1)).isEmpty())
    }

    @Test
    fun `季度顯示與試算表相同`() {
        assertEquals("2026 Q3", SwingQuarter(2026, 3).toString())
    }
}
