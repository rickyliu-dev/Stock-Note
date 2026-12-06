package com.example.stock.core.domain.swing.calc

import com.example.stock.core.domain.swing.model.SwingQuarter
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/** 日曆季的日期計算（卡 41） */
object SwingQuarterCalendar {

    /** 某一天所在的季 */
    fun quarterOf(date: LocalDate): SwingQuarter = SwingQuarter(date.year, (date.monthNumber - 1) / 3 + 1)

    /** 季的第一天，例如 Q3 → 7/1 */
    fun startDate(quarter: SwingQuarter): LocalDate = LocalDate(quarter.year, (quarter.quarter - 1) * 3 + 1, 1)

    /** 季的最後一天，例如 Q3 → 9/30、Q4 → 12/31 */
    fun endDate(quarter: SwingQuarter): LocalDate = startDate(next(quarter)).minus(1, DateTimeUnit.DAY)

    fun next(quarter: SwingQuarter): SwingQuarter =
        if (quarter.quarter == 4) SwingQuarter(quarter.year + 1, 1) else SwingQuarter(quarter.year, quarter.quarter + 1)

    fun previous(quarter: SwingQuarter): SwingQuarter =
        if (quarter.quarter == 1) SwingQuarter(quarter.year - 1, 4) else SwingQuarter(quarter.year, quarter.quarter - 1)

    fun contains(quarter: SwingQuarter, date: LocalDate): Boolean = quarterOf(date) == quarter

    /**
     * 已經結束、但還沒結算的季，由舊到新（到期詢問對話框一季一季問）。
     *
     * 還沒有任何結算紀錄時回傳空清單：第一季的起點 B 要手動輸入（補登），不會自動詢問。
     * @param lastSettled 最後一筆結算的季
     */
    fun dueQuarters(lastSettled: SwingQuarter?, today: LocalDate): List<SwingQuarter> {
        if (lastSettled == null) return emptyList()
        val current = quarterOf(today)
        val due = mutableListOf<SwingQuarter>()
        var quarter = next(lastSettled)
        while (quarter < current) {
            due += quarter
            quarter = next(quarter)
        }
        return due
    }
}
