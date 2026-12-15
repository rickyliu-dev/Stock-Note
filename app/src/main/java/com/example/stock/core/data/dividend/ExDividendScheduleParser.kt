package com.example.stock.core.data.dividend

import com.example.stock.core.domain.dividend.model.ExDividendEvent
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 解析證交所「除權除息預告表」（TWT48U，response=json）的回應（配息提醒，2026-12-15）。純函式，數字不經過 Double。
 *
 * 欄位用名稱找（除權除息日期、股票代號、名稱、現金股利），不寫死位置；只留現金股利大於 0 的。
 * 日期是民國年（例如 114年12月18日、114/12/18、1141218），也接受西元年。
 * stat 不是 OK（例如「沒有符合條件的資料」）時當成沒有預告，不算錯。
 */
object ExDividendScheduleParser {

    /** @throws IllegalArgumentException 格式不符 */
    fun parse(text: String): List<ExDividendEvent> {
        val root = requireNotNull(Json.parseToJsonElement(text.trim()) as? JsonObject) { "不是物件" }
        val stat = (root["stat"] as? JsonPrimitive)?.content
        if (stat != null && !stat.equals("OK", ignoreCase = true)) return emptyList()
        val fields = (root["fields"] as? JsonArray)?.map { (it as? JsonPrimitive)?.content.orEmpty() }
            ?: throw IllegalArgumentException("沒有欄位名稱")
        val dateIndex = fields.indexOfFirst { it.contains("日期") }
        val codeIndex = fields.indexOfFirst { it.contains("代號") }
        val nameIndex = fields.indexOfFirst { it.contains("名稱") }
        val cashIndex = fields.indexOfFirst { it.contains("現金股利") }
        require(dateIndex >= 0 && codeIndex >= 0 && cashIndex >= 0) { "找不到日期、代號或現金股利欄位" }
        val rows = root["data"] as? JsonArray ?: return emptyList()
        return rows.mapNotNull { row ->
            val cells = (row as? JsonArray)?.map { (it as? JsonPrimitive)?.content.orEmpty() } ?: return@mapNotNull null
            val date = cells.getOrNull(dateIndex)?.let(::parseDate) ?: return@mapNotNull null
            val code = cells.getOrNull(codeIndex)?.let(::stripTags)?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val cash = cells.getOrNull(cashIndex)?.let(::stripTags)?.replace(",", "")?.trim()
                ?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 } ?: return@mapNotNull null
            ExDividendEvent(
                code = code,
                name = cells.getOrNull(nameIndex)?.let(::stripTags)?.trim().orEmpty(),
                exDate = date,
                cashDividend = cash.stripTrailingZeros()
            )
        }
    }

    /** 民國或西元日期；認不得回 null */
    internal fun parseDate(text: String): LocalDate? {
        val digits = Regex("\\d+").findAll(stripTags(text)).map { it.value }.toList()
        val (y, m, d) = when {
            digits.size >= 3 -> Triple(digits[0].toInt(), digits[1].toInt(), digits[2].toInt())
            // 1141218（民國 7 碼）或 20251218（西元 8 碼）
            digits.size == 1 && digits[0].length in 7..8 -> {
                val s = digits[0]
                Triple(s.dropLast(4).toInt(), s.takeLast(4).take(2).toInt(), s.takeLast(2).toInt())
            }
            else -> return null
        }
        val year = if (y < 1911) y + 1911 else y
        return runCatching { LocalDate(year, m, d) }.getOrNull()
    }

    private fun stripTags(text: String): String = text.replace(Regex("<[^>]*>"), "")
}
