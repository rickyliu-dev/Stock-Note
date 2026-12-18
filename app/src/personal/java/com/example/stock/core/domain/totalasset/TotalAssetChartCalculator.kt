package com.example.stock.core.domain.totalasset

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/** 整體資產圖的區間（同首頁資產走勢的 1W／1M／1Y／ALL） */
enum class TotalAssetRange(val label: String, private val period: DatePeriod?) {
    WEEK("1W", DatePeriod(days = 7)),
    MONTH("1M", DatePeriod(months = 1)),
    YEAR("1Y", DatePeriod(years = 1)),
    ALL("ALL", null);

    /** 區間的第一天；ALL 是 null（全部） */
    fun startDate(today: LocalDate): LocalDate? = period?.let { today.minus(it) }
}

/**
 * 區間內的變化：以區間第一天為基準。
 * @param percent 第一天合計是 0 或負數時算不出百分比，為 null
 */
data class TotalAssetPeriodChange(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val startTotal: Long,
    val endTotal: Long,
    val percent: Double?
) {
    val change: Long get() = endTotal - startTotal
}

/** 整體資產圖的純計算（2026-12-18）：只看總資產的上下幅度 */
object TotalAssetChartCalculator {

    /** 區間內的紀錄，由舊到新 */
    fun inRange(snapshots: List<TotalAssetSnapshot>, range: TotalAssetRange, today: LocalDate): List<TotalAssetSnapshot> {
        val start = range.startDate(today)
        return snapshots.sortedBy { it.date }.filter { start == null || it.date >= start }
    }

    /**
     * 每一天相對區間第一天的漲跌 %：(當天合計 ÷ 第一天合計 − 1) × 100。
     * 第一天合計 ≤ 0 時算不出來，回傳空清單（畫面改顯示金額）。
     */
    fun percentSeries(points: List<TotalAssetSnapshot>): List<Double> {
        val base = points.firstOrNull()?.total ?: return emptyList()
        if (base <= 0L) return emptyList()
        return points.map { (it.total.toDouble() / base - 1.0) * 100.0 }
    }

    fun periodChange(points: List<TotalAssetSnapshot>): TotalAssetPeriodChange? {
        if (points.size < 2) return null
        val first = points.first()
        val last = points.last()
        return TotalAssetPeriodChange(
            startDate = first.date,
            endDate = last.date,
            startTotal = first.total,
            endTotal = last.total,
            percent = if (first.total > 0L) (last.total.toDouble() / first.total - 1.0) * 100.0 else null
        )
    }
}
