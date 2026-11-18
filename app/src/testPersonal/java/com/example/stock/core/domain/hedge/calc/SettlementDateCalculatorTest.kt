package com.example.stock.core.domain.hedge.calc

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 預期值來自 docs/避險功能架構.md 10.4 */
class SettlementDateCalculatorTest {

    @Test
    fun `202611 的結算日是 2026-11-18`() {
        assertEquals(LocalDate(2026, 11, 18), SettlementDateCalculator.settlementDate("202611"))
    }

    @Test
    fun `202612 的結算日是 2026-12-16`() {
        assertEquals(LocalDate(2026, 12, 16), SettlementDateCalculator.settlementDate("202612"))
    }

    @Test
    fun `1 號剛好是星期三時第三個星期三是 15 號`() {
        // 2026-07-01 是星期三
        assertEquals(LocalDate(2026, 7, 15), SettlementDateCalculator.settlementDate("202607"))
    }

    @Test
    fun `月份格式不對時回傳 null`() {
        assertNull(SettlementDateCalculator.settlementDate("2026-12"))
        assertNull(SettlementDateCalculator.settlementDate("202613"))
        assertNull(SettlementDateCalculator.settlementDate("202600"))
        assertNull(SettlementDateCalculator.settlementDate("2612"))
        assertNull(SettlementDateCalculator.settlementDate(""))
    }

    @Test
    fun `契約月份只接受 yyyyMM`() {
        assertTrue(SettlementDateCalculator.isValidContractMonth("202612"))
        assertFalse(SettlementDateCalculator.isValidContractMonth("12月"))
        assertFalse(SettlementDateCalculator.isValidContractMonth("2026012"))
    }

    @Test
    fun `結算日那一週的星期一是往前兩天`() {
        assertEquals(LocalDate(2026, 12, 14), SettlementDateCalculator.mondayOfWeek(LocalDate(2026, 12, 16)))
        assertEquals(LocalDate(2026, 12, 14), SettlementDateCalculator.mondayOfWeek(LocalDate(2026, 12, 14)))
    }
}
