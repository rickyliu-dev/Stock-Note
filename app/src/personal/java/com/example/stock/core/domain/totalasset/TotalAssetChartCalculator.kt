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

/** 圖要畫哪個數字（2026-12-18）：資產合計，或扣掉質押和貸款的淨值 */
enum class TotalAssetChartValue(val label: String) {
    ASSET("資產"),
    NET("淨值");

    fun of(snapshot: TotalAssetSnapshot): Long = when (this) {
        ASSET -> snapshot.total
        NET -> snapshot.net
    }
}

/**
 * 區間內的變化：以區間第一天為基準。
 * @param percent 第一天合計是 0 或負數時算不出百分比，為 null
 * @param removed 區間內刪掉的其他資產金額（2026-12-24）：只是不再算，不是虧損，所以加回變化裡
 */
data class TotalAssetPeriodChange(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val startTotal: Long,
    val endTotal: Long,
    val percent: Double?,
    val removed: Long = 0L
) {
    val change: Long get() = endTotal - startTotal + removed
}

/** 整體資產圖的純計算（2026-12-18）：只看總資產的上下幅度 */
object TotalAssetChartCalculator {

    /** 區間內的紀錄，由舊到新 */
    fun inRange(snapshots: List<TotalAssetSnapshot>, range: TotalAssetRange, today: LocalDate): List<TotalAssetSnapshot> {
        val start = range.startDate(today)
        return snapshots.sortedBy { it.date }.filter { start == null || it.date >= start }
    }

    /**
     * 每一天相對區間第一天的漲跌 %：(當天 ÷ 第一天 − 1) × 100；value 選資產合計或淨值。
     * 第一天 ≤ 0 時算不出來，回傳空清單（畫面改顯示金額）。
     * @param removals 刪掉的其他資產（2026-12-24）：刪除那天起把少掉的金額加回來，線不會因為刪除往下掉
     */
    fun percentSeries(
        points: List<TotalAssetSnapshot>,
        value: TotalAssetChartValue = TotalAssetChartValue.ASSET,
        removals: List<OtherAssetRemoval> = emptyList()
    ): List<Double> {
        val base = points.firstOrNull()?.let(value::of) ?: return emptyList()
        if (base <= 0L) return emptyList()
        return comparableValues(points, value, removals).map { (it.toDouble() / base - 1.0) * 100.0 }
    }

    /** 每一天和區間第一天比得起來的金額：當天的值，加回第一天以後刪掉的其他資產（2026-12-24） */
    fun comparableValues(
        points: List<TotalAssetSnapshot>,
        value: TotalAssetChartValue,
        removals: List<OtherAssetRemoval>
    ): List<Long> {
        val first = points.firstOrNull() ?: return emptyList()
        return points.map { value.of(it) + OtherAssetCalculator.removedBetween(removals, first.date, it.date) }
    }

    fun periodChange(
        points: List<TotalAssetSnapshot>,
        value: TotalAssetChartValue = TotalAssetChartValue.ASSET,
        removals: List<OtherAssetRemoval> = emptyList()
    ): TotalAssetPeriodChange? {
        if (points.size < 2) return null
        val first = points.first()
        val last = points.last()
        val startTotal = value.of(first)
        val endTotal = value.of(last)
        val removed = OtherAssetCalculator.removedBetween(removals, first.date, last.date)
        return TotalAssetPeriodChange(
            startDate = first.date,
            endDate = last.date,
            startTotal = startTotal,
            endTotal = endTotal,
            percent = if (startTotal > 0L) ((endTotal + removed).toDouble() / startTotal - 1.0) * 100.0 else null,
            removed = removed
        )
    }

    /**
     * 每個點在橫軸上的位置（0 ~ 1），照日期間隔排（2026-12-22）：手動補的點常常一個月一筆，
     * 自動紀錄一天一筆，平均排的話一個月和一天會一樣寬。只有一個點或同一天時都放 0。
     */
    fun xFractions(points: List<TotalAssetSnapshot>): List<Double> {
        if (points.isEmpty()) return emptyList()
        val first = points.first().date.toEpochDays()
        val span = (points.last().date.toEpochDays() - first).toDouble()
        if (span <= 0.0) return points.map { 0.0 }
        return points.map { (it.date.toEpochDays() - first) / span }
    }

    /** 離 [fraction]（0 ~ 1）最近的點；沒有點時 null */
    fun nearestIndex(fractions: List<Double>, fraction: Double): Int? =
        fractions.indices.minByOrNull { kotlin.math.abs(fractions[it] - fraction) }
}
