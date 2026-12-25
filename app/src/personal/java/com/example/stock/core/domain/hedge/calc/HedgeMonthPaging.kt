package com.example.stock.core.domain.hedge.calc

import kotlinx.datetime.LocalDate

/**
 * 表格照年、月換頁（2026-12-23，可花／買回紀錄、選擇權與期貨已平倉、整體資產的過去紀錄共用）：彙總一頁一年，明細一頁一個月。
 * 只在有紀錄的月份之間換，不會停在空的月份。月份格式都是 yyyyMM（畫面用 HedgeFormat.contractMonth 顯示）。
 *
 * 各函式的 months 是有紀錄的月份，新的在前、不重複。
 */
object HedgeMonthPaging {

    /**
     * 現在要顯示的月份。
     *
     * @param selected 使用者換頁選的月份；null 代表最新的月份
     * @return 選的月份還有紀錄就用它；最後一筆被刪掉時改用比它早的最近一個月，再沒有就用比它晚的。沒有任何紀錄是 null
     */
    fun currentMonth(months: List<String>, selected: String?): String? {
        if (selected == null) return months.firstOrNull()
        return months.firstOrNull { it <= selected } ?: months.lastOrNull()
    }

    /** @param byYear true = 一頁一年（彙總），false = 一頁一個月（明細） */
    fun page(months: List<String>, current: String, byYear: Boolean): HedgeMonthPage =
        if (byYear) yearPage(months, current) else monthPage(months, current)

    /** yyyyMM 的年份 */
    fun yearOf(month: String): String = month.take(YEAR_LENGTH)

    /** 日期所在的月份，yyyyMM */
    fun monthOf(date: LocalDate): String =
        date.year.toString().padStart(YEAR_LENGTH, '0') + date.monthNumber.toString().padStart(2, '0')

    private fun monthPage(months: List<String>, current: String) = HedgeMonthPage(
        months = months.filter { it == current },
        earlier = months.firstOrNull { it < current },
        later = months.lastOrNull { it > current }
    )

    /** 換到另一年時停在那一年最新的月份 */
    private fun yearPage(months: List<String>, current: String): HedgeMonthPage {
        val year = yearOf(current)
        val laterYear = months.lastOrNull { yearOf(it) > year }?.let { yearOf(it) }
        return HedgeMonthPage(
            months = months.filter { yearOf(it) == year },
            earlier = months.firstOrNull { yearOf(it) < year },
            later = months.firstOrNull { yearOf(it) == laterYear }
        )
    }

    private const val YEAR_LENGTH = 4
}

/**
 * 換頁後的一頁。
 *
 * @param months 這一頁的月份
 * @param earlier 往前一頁要選的月份；null 代表已經是最早
 * @param later 往後一頁要選的月份；null 代表已經是最新
 */
data class HedgeMonthPage(
    val months: List<String>,
    val earlier: String?,
    val later: String?
) {
    /** 所有紀錄都在這一頁 */
    val isOnlyPage: Boolean get() = earlier == null && later == null
}
