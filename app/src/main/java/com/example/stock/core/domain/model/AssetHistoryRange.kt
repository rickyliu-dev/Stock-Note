package com.example.stock.core.domain.model

import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/** 資產走勢圖的時間範圍 */
enum class AssetHistoryRange(val label: String, private val period: DatePeriod?) {
    WEEK("1W", DatePeriod(days = 7)),
    MONTH("1M", DatePeriod(months = 1)),
    YEAR("1Y", DatePeriod(years = 1)),
    ALL("ALL", null);

    /** 只保留範圍內的紀錄 (snapshots 需依日期由舊到新排序) */
    fun filter(snapshots: List<AssetSnapshot>, today: LocalDate): List<AssetSnapshot> {
        val start = period?.let { today.minus(it).toString() } ?: return snapshots
        return snapshots.filter { it.date >= start }
    }
}
