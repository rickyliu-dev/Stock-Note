package com.example.stock.core.domain.hedge.calc

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus

/**
 * 結算日（避險功能架構 6.6）：契約月份的第三個星期三。
 * 不處理遇到假日順延，畫面要標示「預估」。
 */
object SettlementDateCalculator {

    private val CONTRACT_MONTH_PATTERN = Regex("""\d{6}""")

    /** 契約月份是不是合法的 yyyyMM（年份 2000–2100、月份 01–12） */
    fun isValidContractMonth(contractMonth: String): Boolean = parse(contractMonth) != null

    /** @return 契約月份格式不對時回傳 null */
    fun settlementDate(contractMonth: String): LocalDate? {
        val (year, month) = parse(contractMonth) ?: return null
        val firstDay = LocalDate(year, month, 1)
        // 這個月第一個星期三距離 1 號幾天（DayOfWeek.ordinal：星期一 = 0）
        val daysToFirstWednesday = (DayOfWeek.WEDNESDAY.ordinal - firstDay.dayOfWeek.ordinal + 7) % 7
        return firstDay.plus(daysToFirstWednesday + 14, DateTimeUnit.DAY)
    }

    /** 某一天所在那一週的星期一 */
    fun mondayOfWeek(date: LocalDate): LocalDate =
        date.minus(date.dayOfWeek.ordinal, DateTimeUnit.DAY)

    private fun parse(contractMonth: String): Pair<Int, Int>? {
        if (!CONTRACT_MONTH_PATTERN.matches(contractMonth)) return null
        val year = contractMonth.substring(0, 4).toInt()
        val month = contractMonth.substring(4, 6).toInt()
        if (year !in 2000..2100 || month !in 1..12) return null
        return year to month
    }
}
