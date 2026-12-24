package com.example.stock.core.domain.totalasset

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 整體資產圖的刻度（2026-12-24）：縱軸金額或 %，橫軸日期 */
class TotalAssetChartAxisTest {

    private fun amounts(vararg values: Double): List<String> {
        val scale = TotalAssetChartAxis.valueScale(values.toList(), minStep = 1.0)
        return scale.ticks.map { TotalAssetChartAxis.amountLabel(it, scale) }
    }

    private fun percents(vararg values: Double): List<String> {
        val scale = TotalAssetChartAxis.valueScale(values.toList())
        return scale.ticks.map { TotalAssetChartAxis.percentLabel(it, scale) }
    }

    /** 假裝每個字一樣寬，圖寬 [width] 個字；刻度置中、左右各留兩個字 */
    private fun labels(first: LocalDate, last: LocalDate, width: Int = 48): List<String> =
        TotalAssetChartAxis.dateTicks(first, last) { ticks ->
            ticks.zipWithNext().all { (a, b) ->
                (b.fraction - a.fraction) * width >= (a.label.length + b.label.length) / 2.0 + 2
            }
        }.map { it.label }

    @Test
    fun `金額用萬，刻度取整數`() {
        assertEquals(listOf("50萬", "100萬", "150萬", "200萬"), amounts(380_000.0, 2_100_000.0))
        assertEquals(listOf("196.0萬", "196.5萬", "197.0萬", "197.5萬"), amounts(1_958_000.0, 1_976_000.0))
    }

    @Test
    fun `淨值是負的也標得出來，0 不寫成 0 萬`() {
        assertEquals(listOf("-20萬", "0", "20萬", "40萬"), amounts(-300_000.0, 450_000.0))
    }

    @Test
    fun `金額很小或差距很細時寫完整數字`() {
        assertEquals(listOf("0", "1,000", "2,000", "3,000", "4,000", "5,000"), amounts(0.0, 5_000.0))
        assertEquals(listOf("1,970,000", "1,970,050", "1,970,100"), amounts(1_970_000.0, 1_970_130.0))
        assertEquals(listOf("7", "8"), amounts(7.0, 8.0))
    }

    @Test
    fun `百分比刻度包含負的和小數`() {
        assertEquals(listOf("0%", "100%", "200%", "300%", "400%"), percents(0.0, -15.0, 485.0, 413.26))
        assertEquals(listOf("-0.4%", "-0.2%", "0%", "0.2%"), percents(0.0, -0.45, 0.31))
    }

    @Test
    fun `整條線一樣高時只標那個數字，放正中間`() {
        val flat = TotalAssetChartAxis.valueScale(listOf(1_234_567.0, 1_234_567.0), minStep = 1.0)
        assertEquals(listOf("123.46萬"), flat.ticks.map { TotalAssetChartAxis.amountLabel(it, flat) })
        assertEquals(0.5, flat.fraction(1_234_567.0), 1e-9)
        assertEquals(listOf("0%"), percents(0.0, 1e-14))
    }

    @Test
    fun `刻度都在範圍內，不會太多也不會沒有`() {
        for (range in listOf(3.0, 7.0, 99.0, 101.0, 12_345.0, 1_584_955.0, 99_999_999.0)) {
            for (min in listOf(-5_000_000.0, -1.0, 0.0, 386_000.0)) {
                val scale = TotalAssetChartAxis.valueScale(listOf(min, min + range), minStep = 1.0)
                assertTrue("$min + $range → ${scale.ticks}", scale.ticks.size in 2..7)
                val large = TotalAssetChartAxis.valueScale(listOf(min, min + range), minStep = 1.0, maxIntervals = 4)
                assertTrue("字放大 $min + $range → ${large.ticks}", large.ticks.size in 2..5)
                assertTrue(scale.ticks.all { scale.fraction(it) in -1e-6..1.000001 })
                val labels = scale.ticks.map { TotalAssetChartAxis.amountLabel(it, scale) }
                assertEquals("$min + $range → $labels", labels.size, labels.toSet().size)
            }
        }
    }

    @Test
    fun `一週和一個月標幾月幾號，最後一天一定有`() {
        assertEquals(
            listOf("12/9", "12/11", "12/13", "12/15"),
            labels(LocalDate(2026, 12, 8), LocalDate(2026, 12, 15))
        )
        assertEquals(
            listOf("11/26", "12/3", "12/10", "12/17", "12/24"),
            labels(LocalDate(2026, 11, 24), LocalDate(2026, 12, 24))
        )
    }

    @Test
    fun `跨年時日期帶年份`() {
        assertEquals(
            listOf("2026/12/15", "2026/12/25", "2027/1/4"),
            labels(LocalDate(2026, 12, 10), LocalDate(2027, 1, 4), width = 40)
        )
    }

    @Test
    fun `同一年內標月份，跨年標年月，對齊季初或半年`() {
        assertEquals(
            listOf("4月", "5月", "6月", "7月", "8月", "9月"),
            labels(LocalDate(2026, 3, 5), LocalDate(2026, 9, 20))
        )
        assertEquals(
            listOf("2025/1", "2025/7", "2026/1", "2026/7"),
            labels(LocalDate(2024, 7, 2), LocalDate(2026, 12, 24))
        )
        assertEquals(
            listOf("2020/1", "2022/1", "2024/1", "2026/1"),
            labels(LocalDate(2018, 5, 1), LocalDate(2026, 12, 24))
        )
    }

    @Test
    fun `刻度位置和折線的點用同一把尺`() {
        val first = LocalDate(2024, 6, 29)
        val last = LocalDate(2026, 12, 24)
        val ticks = TotalAssetChartAxis.dateTicks(first, last) { true }
        ticks.forEach { tick ->
            val points = listOf(first, tick.date, last).map {
                TotalAssetSnapshot(date = it, futuresEquity = 0L, cash = 0L, stockValue = 1L)
            }
            assertEquals(TotalAssetChartCalculator.xFractions(points)[1], tick.fraction, 1e-12)
        }
    }

    @Test
    fun `什麼長度的區間都排得出來，太窄時至少標最後一天`() {
        val last = LocalDate(2026, 12, 24)
        for (days in 1..4_000 step 7) {
            val first = LocalDate.fromEpochDays(last.toEpochDays() - days)
            val ticks = TotalAssetChartAxis.dateTicks(first, last) { true }
            assertTrue("$days 天", ticks.size in 2..6)
            assertTrue(ticks.all { it.fraction in 0.0..1.0 })
        }
        assertEquals(listOf("2026/12/24"), TotalAssetChartAxis.dateTicks(LocalDate(2024, 6, 29), last) { false }.map { it.label })
    }
}
