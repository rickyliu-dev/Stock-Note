package com.example.stock.core.domain.asset

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MissingSnapshotDatesTest {

    private fun d(text: String) = LocalDate.parse(text)

    @Test
    fun `只補交易日且跨年`() {
        val tradingDays = listOf("2025-12-30", "2025-12-31", "2026-01-02", "2026-01-05").map(::d)

        val missing = MissingSnapshotDates.find(
            tradingDays = tradingDays,
            from = d("2025-12-30"),
            to = d("2026-01-05"),
            existing = emptySet(),
            limit = null
        )

        // 2026-01-01（元旦）、01-03、01-04（週末）不在交易日清單，不補
        assertEquals(tradingDays, missing)
    }

    @Test
    fun `已經有的日期不補且只補範圍內`() {
        val tradingDays = listOf("2026-01-02", "2026-01-05", "2026-01-06", "2026-01-07").map(::d)

        val missing = MissingSnapshotDates.find(
            tradingDays = tradingDays,
            from = d("2026-01-05"),
            to = d("2026-01-06"),
            existing = setOf("2026-01-05"),
            limit = null
        )

        assertEquals(listOf(d("2026-01-06")), missing)
    }

    @Test
    fun `每次最多補 60 天且從最舊的開始`() {
        val tradingDays = MissingSnapshotDates.weekdays(2026)

        val missing = MissingSnapshotDates.find(tradingDays, d("2026-01-01"), d("2026-12-31"), emptySet(), limit = 60)

        assertEquals(60, missing.size)
        assertEquals(tradingDays.first(), missing.first())
        assertEquals(tradingDays[59], missing.last())
    }

    @Test
    fun `沒有交易日檔的年份用週一到週五`() {
        val days = MissingSnapshotDates.weekdays(2019)

        assertEquals(261, days.size)
        assertTrue(days.none { it.dayOfWeek == DayOfWeek.SATURDAY || it.dayOfWeek == DayOfWeek.SUNDAY })
    }
}
