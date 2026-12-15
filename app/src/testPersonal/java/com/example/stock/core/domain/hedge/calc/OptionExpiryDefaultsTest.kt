package com.example.stock.core.domain.hedge.calc

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class OptionExpiryDefaultsTest {

    @Test
    fun `週一進場 預設同一週的週三`() {
        // 2026-12-14 是週一
        assertEquals(LocalDate(2026, 12, 16), OptionExpiryDefaults.nextWednesday(LocalDate(2026, 12, 14)))
    }

    @Test
    fun `週三進場 預設下一週的週三`() {
        assertEquals(LocalDate(2026, 12, 23), OptionExpiryDefaults.nextWednesday(LocalDate(2026, 12, 16)))
    }

    @Test
    fun `週四進場 預設下一週的週三`() {
        assertEquals(LocalDate(2026, 12, 23), OptionExpiryDefaults.nextWednesday(LocalDate(2026, 12, 17)))
    }
}
