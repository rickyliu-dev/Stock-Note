package com.example.stock.core.domain.hedge.calc

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus

/**
 * 收租價差結算日的預設值（2026-12-15）。只是預設，使用者自己確認或修改：
 * 遇到國定假日結算會往後延，不從選擇權代號推算，避免還要維護假日表、算錯反而誤導。
 */
object OptionExpiryDefaults {

    /** 進場日之後的下一個週三；進場日本身是週三時取下一週（當天結算的週選不會拿來收租） */
    fun nextWednesday(openDate: LocalDate): LocalDate {
        val diff = (DayOfWeek.WEDNESDAY.isoDayNumber - openDate.dayOfWeek.isoDayNumber + 7) % 7
        return openDate.plus(if (diff == 0) 7 else diff, DateTimeUnit.DAY)
    }
}
