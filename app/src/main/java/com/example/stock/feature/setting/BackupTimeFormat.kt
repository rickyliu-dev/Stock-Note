package com.example.stock.feature.setting

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 還原確認框的備份時間：轉成手機時區，格式 2026-12-06 15:34；不知道時間時顯示「不明」 */
object BackupTimeFormat {
    private val formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    fun format(instant: Instant?, zone: ZoneId = ZoneId.systemDefault()): String =
        instant?.atZone(zone)?.format(formatter) ?: "不明"
}
