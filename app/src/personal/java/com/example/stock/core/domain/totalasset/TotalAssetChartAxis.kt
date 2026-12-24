package com.example.stock.core.domain.totalasset

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * 圖的縱軸：畫到的最小和最大值，還有中間要標的整數刻度。
 * @param step 兩個刻度差多少；整條線都一樣高時是 0（只標那一個數字）
 */
data class ChartValueScale(val min: Double, val max: Double, val step: Double, val ticks: List<Double>) {

    /** 在圖上的高度（0 = 最下面、1 = 最上面）；整條線都一樣高時放正中間 */
    fun fraction(value: Double): Double = if (step > 0.0) (value - min) / (max - min) else 0.5
}

/** 橫軸的一個日期刻度；[fraction] 是橫向位置（0 ~ 1），和 [TotalAssetChartCalculator.xFractions] 同一把尺 */
data class ChartDateTick(val date: LocalDate, val label: String, val fraction: Double)

/** 整體資產圖的刻度（2026-12-24）：縱軸金額或 %，橫軸日期 */
object TotalAssetChartAxis {

    const val MAX_VALUE_INTERVALS = 6
    private const val MAX_DATE_TICKS = 6
    private const val WAN = 10_000.0
    private val STEP_BASES = listOf(1.0, 2.0, 5.0, 10.0)
    private val DAY_STEPS = listOf(1, 2, 3, 5, 7, 10, 14)
    private val MONTH_STEPS = listOf(1, 2, 3, 6, 12, 24, 60, 120)
    private val symbols = DecimalFormatSymbols(Locale.US)

    /**
     * 縱軸範圍貼著資料，刻度取 1、2、5 的倍數，至少標兩個。
     * @param values 要畫的數字，不能是空的
     * @param minStep 刻度最小差多少（金額是整數元，用 1）
     * @param maxIntervals 大約最多分幾格；字放大、放不下時調小
     */
    fun valueScale(
        values: List<Double>,
        minStep: Double = 0.0,
        maxIntervals: Int = MAX_VALUE_INTERVALS
    ): ChartValueScale {
        val min = values.min()
        val max = values.max()
        val range = max - min
        // 小數誤差造成的極小差距也當成一樣高，不然會標出一排看起來相同的數字
        if (range <= maxOf(abs(min), abs(max), 1.0) * 1e-9) return ChartValueScale(min, max, 0.0, listOf(min))

        val rough = range / maxOf(maxIntervals, 1)
        val magnitude = 10.0.pow(floor(log10(rough)))
        val nice = STEP_BASES.map { it * magnitude }
        val index = nice.indexOfFirst { it >= rough * (1 - 1e-9) }
        // 只標得出一個數字時看不出一格多少，改用再細一級的刻度
        return listOf(nice[index], nice.getOrElse(index - 1) { nice[index] / 2 })
            .map { step -> maxOf(step, minStep) }
            .map { step -> ChartValueScale(min, max, step, multiplesOf(step, min, max)) }
            .let { (coarse, fine) -> if (coarse.ticks.size >= 2) coarse else fine }
    }

    private fun multiplesOf(step: Double, min: Double, max: Double): List<Double> {
        val first = ceil(min / step - 1e-9).toLong()
        val last = floor(max / step + 1e-9).toLong()
        return (first..last).map { it * step }
    }

    /** 縱軸的金額：一萬以上用「萬」（197.5萬），刻度很細或金額很小時寫完整數字 */
    fun amountLabel(value: Double, scale: ChartValueScale): String {
        val largest = maxOf(abs(scale.min), abs(scale.max))
        val tooFine = scale.step > 0.0 && scale.step < WAN / 100
        if (largest < WAN || tooFine) return format(value, 0)
        val decimals = if (scale.step > 0.0) decimalsOf(scale.step / WAN) else 2
        return if (value == 0.0) "0" else format(value / WAN, decimals) + "萬"
    }

    /** 縱軸的 %：100%、-2.5% */
    fun percentLabel(value: Double, scale: ChartValueScale): String =
        format(value, if (scale.step > 0.0) decimalsOf(scale.step) else 2) + "%"

    /**
     * 橫軸的日期：從最密的排法開始試，用第一個 [fits] 說放得下的。短區間標「12/18」（最後一天一定有），
     * 長區間標每月、每季、每半年或每年的 1 號（「7月」）；區間跨年時都帶年份（「2026/12/18」「2025/7」）。
     * @param fits 這組刻度的文字在畫面上會不會擠在一起
     */
    fun dateTicks(first: LocalDate, last: LocalDate, fits: (List<ChartDateTick>) -> Boolean): List<ChartDateTick> {
        val firstDay = first.toEpochDays()
        val span = last.toEpochDays() - firstDay
        val withYear = first.year != last.year
        fun tick(date: LocalDate, label: String) =
            ChartDateTick(date, label, if (span > 0) (date.toEpochDays() - firstDay).toDouble() / span else 0.0)

        fun dayTick(date: LocalDate): ChartDateTick {
            val monthDay = "${date.monthNumber}/${date.dayOfMonth}"
            return tick(date, if (withYear) "${date.year}/$monthDay" else monthDay)
        }
        if (span <= 0) return listOf(dayTick(last))

        val byDay = DAY_STEPS.asSequence()
            .filter { span / it + 1 <= MAX_DATE_TICKS }
            .map { step -> (span / step downTo 0).map { dayTick(last.minus(DatePeriod(days = it * step))) } }
        val byMonth = MONTH_STEPS.asSequence().map { step ->
            monthStarts(first, last, step).map {
                tick(it, if (withYear) "${it.year}/${it.monthNumber}" else "${it.monthNumber}月")
            }
        }
        return (byDay + byMonth + sequenceOf(listOf(dayTick(first), dayTick(last))))
            .filter { it.size in 2..MAX_DATE_TICKS }
            .firstOrNull(fits)
            ?: listOf(dayTick(last))
    }

    /** 區間內的每月 1 號，每 [step] 個月一個，固定對齊年初（半年 = 1 月和 7 月） */
    private fun monthStarts(first: LocalDate, last: LocalDate, step: Int): List<LocalDate> {
        val firstMonth = first.year * 12 + first.monthNumber - 1
        var month = ceil(firstMonth.toDouble() / step).toInt() * step
        if (month == firstMonth && first.dayOfMonth > 1) month += step
        return generateSequence(LocalDate(month / 12, month % 12 + 1, 1)) { it.plus(DatePeriod(months = step)) }
            .takeWhile { it <= last }
            .toList()
    }

    /** 1、2、5 倍數的刻度要幾位小數才寫得完整 */
    private fun decimalsOf(step: Double): Int = maxOf(0, ceil(-log10(step) - 1e-9).toInt())

    private fun format(value: Double, decimals: Int): String {
        val pattern = if (decimals > 0) "#,##0." + "0".repeat(decimals) else "#,##0"
        val text = DecimalFormat(pattern, symbols).format(value)
        // 0 不補小數；很小的負數四捨五入後也不會變成「-0.0」
        return if (text.none { it in '1'..'9' }) "0" else text
    }
}
