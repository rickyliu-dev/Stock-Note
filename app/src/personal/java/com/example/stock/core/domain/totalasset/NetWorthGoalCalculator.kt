package com.example.stock.core.domain.totalasset

import kotlin.math.ceil
import kotlin.math.roundToLong
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * 淨值目標的進度（2026-12-19）。
 *
 * @param goal 目標淨值（元）
 * @param current 現在的淨值（最新一筆紀錄）
 * @param fraction 進度 = 現在 ÷ 目標，可以超過 1 或是負的（淨值是負的時）
 * @param remaining 還差多少（元），已經到了是 0
 * @param pace 照目前速度的推算；資料不夠時 null
 */
data class NetWorthGoalProgress(
    val goal: Long,
    val current: Long,
    val currentDate: LocalDate,
    val fraction: Double,
    val remaining: Long,
    val pace: NetWorthPace?
) {
    val reached: Boolean get() = current >= goal
}

/**
 * 目前速度（2026-12-19）：用最近 [NetWorthGoalCalculator.LOOKBACK_DAYS] 天內最早和最新兩筆淨值，算平均每月增加多少，直線推算。
 *
 * @param fromDate 推算用的最早一筆的日期
 * @param monthlyGain 平均每月增加（元），可以是負的
 * @param projectedDate 照這個速度大概哪天到；已經到了、或速度 ≤ 0 時 null
 */
data class NetWorthPace(
    val fromDate: LocalDate,
    val months: Double,
    val monthlyGain: Long,
    val projectedDate: LocalDate?
)

object NetWorthGoalCalculator {

    /** 往回看一年 */
    const val LOOKBACK_DAYS = 365

    /** 不到 60 天算不出速度（太短，一次漲跌就會讓推算差很多） */
    const val MIN_DAYS = 60

    private const val DAYS_PER_MONTH = 30.4375

    /** 推算超過 100 年就當作到不了 */
    private const val MAX_MONTHS = 1200.0

    /**
     * @param snapshots 整體資產的紀錄（負債已經補好），順序不拘
     * @param removals 刪掉的其他資產（2026-12-24）：不是虧損，算速度時加回來
     * @return 沒有目標、目標 ≤ 0 或沒有任何紀錄時 null
     */
    fun progress(goal: Long?, snapshots: List<TotalAssetSnapshot>, removals: List<OtherAssetRemoval> = emptyList()): NetWorthGoalProgress? {
        if (goal == null || goal <= 0L) return null
        val sorted = snapshots.sortedBy { it.date }
        val latest = sorted.lastOrNull() ?: return null
        val current = latest.net
        return NetWorthGoalProgress(
            goal = goal,
            current = current,
            currentDate = latest.date,
            fraction = current.toDouble() / goal,
            remaining = (goal - current).coerceAtLeast(0L),
            pace = pace(goal, sorted, latest, removals)
        )
    }

    private fun pace(
        goal: Long,
        sorted: List<TotalAssetSnapshot>,
        latest: TotalAssetSnapshot,
        removals: List<OtherAssetRemoval>
    ): NetWorthPace? {
        val windowStart = latest.date.minus(DatePeriod(days = LOOKBACK_DAYS))
        val window = sorted.filter { it.date >= windowStart }
        val first = window.first()
        val days = first.date.daysUntil(latest.date)
        if (days < MIN_DAYS) return null
        val months = days / DAYS_PER_MONTH
        val removed = OtherAssetCalculator.removedBetween(removals, first.date, latest.date)
        val monthlyGain = ((latest.net - first.net + removed) / months).roundToLong()
        val remaining = goal - latest.net
        val projected = when {
            remaining <= 0L || monthlyGain <= 0L -> null
            else -> {
                val needed = ceil(remaining.toDouble() / monthlyGain)
                if (needed > MAX_MONTHS) null else latest.date.plus(DatePeriod(months = needed.toInt()))
            }
        }
        return NetWorthPace(
            fromDate = first.date,
            months = months,
            monthlyGain = monthlyGain,
            projectedDate = projected
        )
    }
}
