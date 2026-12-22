package com.example.stock.core.domain.totalasset

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 整體資產圖（2026-12-18）：以區間第一天為基準看漲跌 % */
class TotalAssetChartCalculatorTest {

    private val today = LocalDate(2026, 12, 18)

    private fun point(date: LocalDate, total: Long) =
        TotalAssetSnapshot(date = date, futuresEquity = 0L, cash = 0L, stockValue = total)

    private val points = listOf(
        point(LocalDate(2026, 10, 1), 500_000L),
        point(LocalDate(2026, 12, 1), 1_000_000L),
        point(LocalDate(2026, 12, 12), 1_050_000L),
        point(LocalDate(2026, 12, 18), 980_000L)
    )

    @Test
    fun `區間只留範圍內的日子，由舊到新`() {
        val week = TotalAssetChartCalculator.inRange(points.reversed(), TotalAssetRange.WEEK, today)
        assertEquals(listOf(LocalDate(2026, 12, 12), LocalDate(2026, 12, 18)), week.map { it.date })

        assertEquals(4, TotalAssetChartCalculator.inRange(points, TotalAssetRange.ALL, today).size)
    }

    @Test
    fun `漲跌百分比相對區間第一天`() {
        val month = TotalAssetChartCalculator.inRange(points, TotalAssetRange.MONTH, today)
        val percents = TotalAssetChartCalculator.percentSeries(month)

        assertEquals(3, percents.size)
        assertEquals(0.0, percents[0], 1e-9)
        assertEquals(5.0, percents[1], 1e-9)
        assertEquals(-2.0, percents[2], 1e-9)
    }

    @Test
    fun `區間變化：金額與百分比`() {
        val month = TotalAssetChartCalculator.inRange(points, TotalAssetRange.MONTH, today)
        val change = TotalAssetChartCalculator.periodChange(month)!!

        assertEquals(LocalDate(2026, 12, 1), change.startDate)
        assertEquals(-20_000L, change.change)
        assertEquals(-2.0, change.percent!!, 1e-9)
    }

    @Test
    fun `第一天合計是 0 時算不出百分比`() {
        val zeroStart = listOf(point(LocalDate(2026, 12, 1), 0L), point(LocalDate(2026, 12, 2), 100L))

        assertTrue(TotalAssetChartCalculator.percentSeries(zeroStart).isEmpty())
        assertNull(TotalAssetChartCalculator.periodChange(zeroStart)!!.percent)
    }

    @Test
    fun `只有一天時沒有區間變化`() {
        assertNull(TotalAssetChartCalculator.periodChange(points.take(1)))
    }

    @Test
    fun `淨值：資產扣負債後看漲跌`() {
        val withDebt = listOf(
            TotalAssetSnapshot(LocalDate(2026, 12, 1), 0L, 0L, 1_000_000L, debt = 500_000L),
            // 質押借 200,000 買股票：資產多 200,000，淨值不變
            TotalAssetSnapshot(LocalDate(2026, 12, 18), 0L, 0L, 1_200_000L, debt = 700_000L)
        )
        assertEquals(
            listOf(0.0, 20.0),
            TotalAssetChartCalculator.percentSeries(withDebt, TotalAssetChartValue.ASSET).map { Math.round(it * 100) / 100.0 }
        )
        assertEquals(listOf(0.0, 0.0), TotalAssetChartCalculator.percentSeries(withDebt, TotalAssetChartValue.NET))
        val change = TotalAssetChartCalculator.periodChange(withDebt, TotalAssetChartValue.NET)!!
        assertEquals(500_000L, change.startTotal)
        assertEquals(0L, change.change)
    }

    @Test
    fun `淨值第一天是負的時算不出百分比`() {
        val negative = listOf(
            TotalAssetSnapshot(LocalDate(2026, 12, 1), 0L, 0L, 100_000L, debt = 300_000L),
            TotalAssetSnapshot(LocalDate(2026, 12, 18), 0L, 0L, 150_000L, debt = 300_000L)
        )
        assertTrue(TotalAssetChartCalculator.percentSeries(negative, TotalAssetChartValue.NET).isEmpty())
        assertNull(TotalAssetChartCalculator.periodChange(negative, TotalAssetChartValue.NET)!!.percent)
    }

    @Test
    fun `橫軸照日期間隔排，一個月比一天寬`() {
        val spaced = listOf(
            point(LocalDate(2026, 11, 1), 1L),
            point(LocalDate(2026, 12, 1), 1L),
            point(LocalDate(2026, 12, 31), 1L)
        )
        assertEquals(listOf(0.0, 0.5, 1.0), TotalAssetChartCalculator.xFractions(spaced))
        assertEquals(listOf(0.0), TotalAssetChartCalculator.xFractions(spaced.take(1)))
    }

    @Test
    fun `點最近的那個點`() {
        val fractions = listOf(0.0, 0.9, 1.0)
        assertEquals(0, TotalAssetChartCalculator.nearestIndex(fractions, 0.4))
        assertEquals(1, TotalAssetChartCalculator.nearestIndex(fractions, 0.8))
        assertEquals(2, TotalAssetChartCalculator.nearestIndex(fractions, 1.2))
        assertNull(TotalAssetChartCalculator.nearestIndex(emptyList(), 0.5))
    }
}
