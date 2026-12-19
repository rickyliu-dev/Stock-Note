package com.example.stock.core.domain.totalasset

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NetWorthGoalCalculatorTest {

    private fun point(date: String, net: Long, debt: Long = 0L, estimated: Boolean = false) = TotalAssetSnapshot(
        date = LocalDate.parse(date),
        futuresEquity = 0L,
        cash = net + debt,
        stockValue = 0L,
        debt = debt,
        estimated = estimated
    )

    @Test
    fun noGoal_orNoSnapshots_isNull() {
        assertNull(NetWorthGoalCalculator.progress(null, listOf(point("2026-12-19", 1))))
        assertNull(NetWorthGoalCalculator.progress(0L, listOf(point("2026-12-19", 1))))
        assertNull(NetWorthGoalCalculator.progress(10_000_000L, emptyList()))
    }

    @Test
    fun progress_usesLatestNet_afterDebt() {
        val result = NetWorthGoalCalculator.progress(
            10_000_000L,
            listOf(point("2026-12-19", 1_000_000L, debt = 800_000L), point("2026-12-01", 900_000L))
        )!!
        assertEquals(1_000_000L, result.current)
        assertEquals(0.1, result.fraction, 1e-9)
        assertEquals(9_000_000L, result.remaining)
        assertFalse(result.reached)
        // 只有 18 天，算不出速度
        assertNull(result.pace)
    }

    @Test
    fun pace_linearProjection() {
        // 365 天從 100 萬到 220 萬：每月約 10 萬（365 天 = 11.99 個月）；還差 780 萬 → 78 個月
        val result = NetWorthGoalCalculator.progress(
            10_000_000L,
            listOf(
                point("2025-12-19", 1_000_000L, estimated = true),
                point("2026-06-19", 1_500_000L, estimated = true),
                point("2026-12-19", 2_200_000L)
            )
        )!!
        val pace = assertNotNullPace(result)
        assertEquals(LocalDate(2025, 12, 19), pace.fromDate)
        assertEquals(100_068L, pace.monthlyGain)
        assertEquals(LocalDate(2033, 6, 19), pace.projectedDate)
        assertTrue(pace.includesEstimated)
    }

    @Test
    fun pace_ignoresPointsOlderThanOneYear() {
        val result = NetWorthGoalCalculator.progress(
            10_000_000L,
            listOf(point("2020-01-01", 0L), point("2026-06-22", 1_000_000L), point("2026-12-19", 1_600_000L))
        )!!
        val pace = assertNotNullPace(result)
        assertEquals(LocalDate(2026, 6, 22), pace.fromDate)
        assertFalse(pace.includesEstimated)
    }

    @Test
    fun pace_negative_hasNoProjectedDate() {
        val result = NetWorthGoalCalculator.progress(
            10_000_000L,
            listOf(point("2026-09-01", 2_000_000L), point("2026-12-19", 1_800_000L))
        )!!
        val pace = assertNotNullPace(result)
        assertTrue(pace.monthlyGain < 0L)
        assertNull(pace.projectedDate)
    }

    @Test
    fun reached_hasNoRemaining_andNoProjectedDate() {
        val result = NetWorthGoalCalculator.progress(
            1_000_000L,
            listOf(point("2026-09-01", 900_000L), point("2026-12-19", 1_200_000L))
        )!!
        assertTrue(result.reached)
        assertEquals(0L, result.remaining)
        assertNull(result.pace!!.projectedDate)
    }

    private fun assertNotNullPace(result: NetWorthGoalProgress): NetWorthPace {
        assertNotNull(result.pace)
        return result.pace!!
    }
}
