package com.example.stock.core.domain.totalasset.report

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/**
 * 月報的一個月（2026-12-19）。kotlinx-datetime 0.6 還沒有 YearMonth，自己做一個。
 * 存檔和深層連結用「2026-11」這種字串。
 */
data class ReportMonth(val year: Int, val month: Int) : Comparable<ReportMonth> {

    init {
        require(month in 1..12) { "month must be 1..12" }
    }

    val firstDay: LocalDate get() = LocalDate(year, month, 1)

    val lastDay: LocalDate get() = next().firstDay.minus(DatePeriod(days = 1))

    operator fun contains(date: LocalDate): Boolean = date.year == year && date.monthNumber == month

    fun next(): ReportMonth = if (month == 12) ReportMonth(year + 1, 1) else ReportMonth(year, month + 1)

    fun previous(): ReportMonth = if (month == 1) ReportMonth(year - 1, 12) else ReportMonth(year, month - 1)

    override fun compareTo(other: ReportMonth): Int = compareValuesBy(this, other, { it.year }, { it.month })

    /** 「2026-11」 */
    override fun toString(): String = "$year-${month.toString().padStart(2, '0')}"

    companion object {
        fun of(date: LocalDate): ReportMonth = ReportMonth(date.year, date.monthNumber)

        /** 「2026-11」→ ReportMonth；格式不對時 null */
        fun parse(text: String?): ReportMonth? {
            val parts = text?.split("-") ?: return null
            if (parts.size != 2) return null
            val year = parts[0].toIntOrNull() ?: return null
            val month = parts[1].toIntOrNull() ?: return null
            return if (month in 1..12) ReportMonth(year, month) else null
        }

        /** from 到 to（含），由舊到新 */
        fun range(from: ReportMonth, to: ReportMonth): List<ReportMonth> = buildList {
            var m = from
            while (m <= to) {
                add(m)
                m = m.next()
            }
        }
    }
}
