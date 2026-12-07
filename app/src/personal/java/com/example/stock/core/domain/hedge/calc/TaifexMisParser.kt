package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.TaifexMisQuote
import com.example.stock.core.domain.hedge.model.TaifexMisSession
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 解析期交所 MIS getQuoteList 的回應（雜項 24 第二段；樣本見 testPersonal/resources/taifex/mis_*）。
 *
 * - 只取月契約：`SymbolID` = 商品代號（3 碼）＋月份字母（A–L ＝ 1–12 月）＋年份個位數＋`-F`（日盤）或 `-M`（夜盤）。
 *   現貨（-S）、指數（-P）、iNAV（-E）、週契約（例如 MX2L6，前三碼不是商品代號）都跳過。
 * - 日盤：有 `SettlementPrice` 就是收盤後的當天結算價（時間當作 13:45）；沒有就用 `CLastPrice` 成交價。
 * - 夜盤：用 `CLastPrice`；`CTime` 早於 08:00 代表過了午夜，日期加一天（CDate 是夜盤開始那天）。
 * 格式不對或 RtCode 不是 0 時回傳空清單（呼叫端列為抓不到）。
 */
object TaifexMisParser {

    private val SYMBOL = Regex("""^([A-Z0-9]{3})([A-L])(\d)-([FM])$""")
    private val SETTLEMENT_TIME = LocalTime(13, 45)
    private val NIGHT_ROLLOVER = LocalTime(8, 0)
    private val json = Json { ignoreUnknownKeys = true }

    /**
     * @param misCode 這次查的商品代號（只留前三碼相同的）
     * @param today 用來把年份個位數換成完整年份
     */
    fun parse(text: String, misCode: String, session: TaifexMisSession, today: LocalDate): List<TaifexMisQuote> {
        val root = try {
            json.parseToJsonElement(text.trim()).jsonObject
        } catch (e: Exception) {
            return emptyList()
        }
        if (root.string("RtCode") != "0") return emptyList()
        val list = try {
            root["RtData"]?.jsonObject?.get("QuoteList")?.jsonArray ?: return emptyList()
        } catch (e: IllegalArgumentException) {
            return emptyList()
        }
        return list.mapNotNull { element ->
            val item = element as? JsonObject ?: return@mapNotNull null
            toQuote(item, misCode, session, today)
        }
    }

    private fun toQuote(item: JsonObject, misCode: String, session: TaifexMisSession, today: LocalDate): TaifexMisQuote? {
        val match = SYMBOL.matchEntire(item.string("SymbolID") ?: return null) ?: return null
        val (code, monthLetter, yearDigit, suffix) = match.destructured
        if (code != misCode) return null
        if ((session == TaifexMisSession.DAY) != (suffix == "F")) return null
        val date = parseDate(item.string("CDate")) ?: return null
        val contractMonth = contractMonth(monthLetter[0], yearDigit[0], today)

        val settlement = if (session == TaifexMisSession.DAY) priceTimes100(item.string("SettlementPrice")) else null
        if (settlement != null) {
            return TaifexMisQuote(misCode, contractMonth, settlement, true, date, date.atTime(SETTLEMENT_TIME))
        }
        val last = priceTimes100(item.string("CLastPrice")) ?: return null
        val time = parseTime(item.string("CTime")) ?: return null
        val quoteDate = if (session == TaifexMisSession.NIGHT && time < NIGHT_ROLLOVER) date.plus(1, DateTimeUnit.DAY) else date
        return TaifexMisQuote(misCode, contractMonth, last, false, date, quoteDate.atTime(time))
    }

    /** 月份字母＋年份個位數 → yyyyMM；年份取離今年最近、不早於去年的那一個 */
    internal fun contractMonth(monthLetter: Char, yearDigit: Char, today: LocalDate): String {
        val month = monthLetter - 'A' + 1
        val decade = today.year - today.year % 10
        var year = decade + (yearDigit - '0')
        if (year < today.year - 1) year += 10
        return "%04d%02d".format(year, month)
    }

    private fun JsonObject.string(key: String): String? {
        val element = this[key] ?: return null
        val primitive = element as? JsonPrimitive ?: return null
        return primitive.content.trim().takeIf { it.isNotEmpty() && it != "null" }
    }

    private fun priceTimes100(text: String?): Long? {
        val value = text?.replace(",", "")?.toBigDecimalOrNull() ?: return null
        if (value.signum() <= 0) return null
        return value.movePointRight(2).setScale(0, RoundingMode.HALF_UP).toLong()
    }

    private fun parseDate(text: String?): LocalDate? {
        if (text == null || text.length != 8 || !text.all { it.isDigit() }) return null
        return try {
            LocalDate(text.substring(0, 4).toInt(), text.substring(4, 6).toInt(), text.substring(6, 8).toInt())
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private fun parseTime(text: String?): LocalTime? {
        if (text == null || text.length != 6 || !text.all { it.isDigit() }) return null
        return try {
            LocalTime(text.substring(0, 2).toInt(), text.substring(2, 4).toInt(), text.substring(4, 6).toInt())
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private fun String.toBigDecimalOrNull(): BigDecimal? = try {
        BigDecimal(this)
    } catch (e: NumberFormatException) {
        null
    }
}
