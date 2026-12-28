package com.example.stock.core.domain.positionfile

import java.math.BigDecimal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * 部位檔的文字內容（CSV，格式說明見 docs/部位檔.md）。
 * 第一列是寫入時間，第二列是欄位名稱，之後一檔股票一列；沒有持股時只有前兩列。
 */
object PositionFileFormatter {

    private const val HEADER = "代號,名稱,股數,平均成本,買進日"

    // 帶時差，出國時也看得出是哪個時間
    private val timeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss xxx", Locale.US)

    fun format(rows: List<PositionFileRow>, writtenAt: Instant, zone: ZoneId = ZoneId.systemDefault()): String =
        buildString {
            append("更新時間,").append(writtenAt.atZone(zone).format(timeFormatter)).append('\n')
            append(HEADER).append('\n')
            rows.forEach { row ->
                append(
                    listOf(
                        quoted(row.symbol),
                        quoted(row.name),
                        BigDecimal.valueOf(row.shares).stripTrailingZeros().toPlainString(),
                        String.format(Locale.US, "%.2f", row.avgCost), // 和畫面一樣到小數兩位
                        row.buyDates.joinToString(" ")
                    ).joinToString(",")
                ).append('\n')
            }
        }

    /** 有逗號、引號或換行才加引號 */
    private fun quoted(text: String): String =
        if (text.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${text.replace("\"", "\"\"")}\""
        } else {
            text
        }
}
