package com.example.stock.core.domain.asset

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AssetChartCalculatorTest {

    private fun point(date: String, total: Double, invested: Double?) =
        AssetHistoryPoint(date = date, totalAssets = total, investedCapital = invested)

    @Test
    fun `入金或匯入讓總資產上升時累積損益的點不變`() {
        val points = listOf(
            point("2026-12-01", 100_000.0, 90_000.0),
            // 匯入一批持股：總資產與投入本金一起增加 500,000
            point("2026-12-02", 600_000.0, 590_000.0)
        )

        assertEquals(listOf(10_000.0, 10_000.0), AssetChartCalculator.values(points, AssetChartMode.CUMULATIVE_PROFIT))
        assertEquals(listOf(100_000.0, 600_000.0), AssetChartCalculator.values(points, AssetChartMode.TOTAL_ASSETS))
    }

    @Test
    fun `總資產模式的期間變化拆成投入與損益`() {
        val points = listOf(
            point("2026-12-01", 100_000.0, 90_000.0),
            point("2026-12-02", 130_000.0, 110_000.0),
            point("2026-12-03", 135_000.0, 120_000.0)
        )

        val change = AssetChartCalculator.periodChange(points, AssetChartMode.TOTAL_ASSETS)!!

        assertEquals("2026-12-01", change.startDate)
        assertEquals("2026-12-03", change.endDate)
        assertEquals(35_000.0, change.change, 0.0)
        assertNull(change.percent)
        assertEquals(30_000.0, change.investedChange!!, 0.0)
        assertEquals(5_000.0, change.profitChange!!, 0.0)
    }

    @Test
    fun `累積損益模式略過沒有投入本金的舊資料`() {
        val points = listOf(
            point("2026-11-30", 80_000.0, null),
            point("2026-12-01", 100_000.0, 90_000.0),
            point("2026-12-02", 103_000.0, 90_000.0)
        )

        assertEquals(
            listOf("2026-12-01", "2026-12-02"),
            AssetChartCalculator.visiblePoints(points, AssetChartMode.CUMULATIVE_PROFIT).map { it.date }
        )
        val change = AssetChartCalculator.periodChange(points, AssetChartMode.CUMULATIVE_PROFIT)!!
        assertEquals("2026-12-01", change.startDate)
        assertEquals(3_000.0, change.change, 0.0)
        // 時間加權報酬：3,000 ÷ 前一點總資產 100,000
        assertEquals(3.0, change.percent!!, 1e-9)
        assertNull(change.investedChange)
    }

    @Test
    fun `總資產模式期初是舊資料時照畫但不拆投入與損益`() {
        val points = listOf(
            point("2026-11-30", 80_000.0, null),
            point("2026-12-01", 100_000.0, 90_000.0)
        )

        val change = AssetChartCalculator.periodChange(points, AssetChartMode.TOTAL_ASSETS)!!

        assertEquals(2, AssetChartCalculator.values(points, AssetChartMode.TOTAL_ASSETS).size)
        assertEquals(20_000.0, change.change, 0.0)
        assertNull(change.investedChange)
        assertNull(change.profitChange)
    }

    @Test
    fun `可畫的點少於兩個時沒有期間變化`() {
        val points = listOf(
            point("2026-11-30", 80_000.0, null),
            point("2026-12-01", 100_000.0, 90_000.0)
        )

        assertNull(AssetChartCalculator.periodChange(points, AssetChartMode.CUMULATIVE_PROFIT))
        assertNull(AssetChartCalculator.periodChange(emptyList(), AssetChartMode.TOTAL_ASSETS))
    }

    @Test
    fun `總資產模式不顯示百分比`() {
        val points = listOf(
            point("2026-12-01", 0.0, 0.0),
            point("2026-12-02", 50_000.0, 50_000.0)
        )

        assertNull(AssetChartCalculator.periodChange(points, AssetChartMode.TOTAL_ASSETS)!!.percent)
    }

    @Test
    fun `時間加權報酬率不受期末大筆入金稀釋`() {
        val points = listOf(
            point("2026-12-01", 100_000.0, 100_000.0),
            // 月中賺 10,000
            point("2026-12-15", 110_000.0, 100_000.0),
            // 月底入金 900,000：總資產與投入本金一起增加，損益不變
            point("2026-12-31", 1_010_000.0, 1_000_000.0)
        )

        assertEquals(0.10, AssetChartCalculator.timeWeightedReturn(points)!!, 1e-9)
    }

    @Test
    fun `時間加權報酬率逐段連乘`() {
        val points = listOf(
            point("2026-12-01", 100_000.0, 100_000.0),
            point("2026-12-02", 110_000.0, 100_000.0), // +10%
            point("2026-12-03", 99_000.0, 100_000.0)   // −10%（11,000 ÷ 110,000）
        )

        assertEquals(-0.01, AssetChartCalculator.timeWeightedReturn(points)!!, 1e-9)
    }

    @Test
    fun `前一點總資產為 0 的區段略過`() {
        val points = listOf(
            point("2026-12-01", 0.0, -5_000.0),     // 賣光、沒有現金，累積損益 5,000
            point("2026-12-02", 100_000.0, 95_000.0), // 買進當天：沒有基準，略過
            point("2026-12-03", 105_000.0, 95_000.0)  // +5,000 ÷ 100,000
        )

        assertEquals(0.05, AssetChartCalculator.timeWeightedReturn(points)!!, 1e-9)
        assertNull(AssetChartCalculator.timeWeightedReturn(points.take(2)))
    }
}
