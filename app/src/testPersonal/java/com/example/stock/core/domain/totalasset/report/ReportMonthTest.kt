package com.example.stock.core.domain.totalasset.report

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportMonthTest {

    @Test
    fun `第一天、最後一天、跨年`() {
        assertEquals(LocalDate(2026, 2, 28), ReportMonth(2026, 2).lastDay)
        assertEquals(LocalDate(2028, 2, 29), ReportMonth(2028, 2).lastDay)
        assertEquals(LocalDate(2026, 12, 31), ReportMonth(2026, 12).lastDay)
        assertEquals(ReportMonth(2027, 1), ReportMonth(2026, 12).next())
        assertEquals(ReportMonth(2025, 12), ReportMonth(2026, 1).previous())
    }

    @Test
    fun `字串來回轉換`() {
        assertEquals("2026-03", ReportMonth(2026, 3).toString())
        assertEquals(ReportMonth(2026, 3), ReportMonth.parse("2026-03"))
        assertNull(ReportMonth.parse(null))
        assertNull(ReportMonth.parse("2026-13"))
        assertNull(ReportMonth.parse("abc"))
    }

    @Test
    fun `比較和範圍`() {
        assertTrue(ReportMonth(2026, 12) > ReportMonth(2026, 11))
        assertTrue(ReportMonth(2027, 1) > ReportMonth(2026, 12))
        assertEquals(
            listOf(ReportMonth(2026, 11), ReportMonth(2026, 12), ReportMonth(2027, 1)),
            ReportMonth.range(ReportMonth(2026, 11), ReportMonth(2027, 1))
        )
        assertTrue(LocalDate(2026, 12, 31) in ReportMonth(2026, 12))
        assertFalse(LocalDate(2027, 1, 1) in ReportMonth(2026, 12))
    }
}
