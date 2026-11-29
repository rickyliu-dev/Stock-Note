package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.TaifexDailyQuote
import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/**
 * 解析期交所 OpenAPI `GET /v1/DailyMarketReportFut` 的回應（卡 3-6）。純函式，可用存下來的真實回應做測試。
 *
 * 同一個網址實測會回兩種格式（讀取交給 [TaifexTableReader]），兩種都接受：
 * - JSON：物件陣列，欄位名是英文（`Date`、`Contract`、`ContractMonth(Week)`、`Last`、`SettlementPrice`、`TradingSession`）。
 * - CSV：UTF-8（含 BOM），標題是中文；依標題名稱找欄位，不靠欄位順序。
 * 兩種格式的值相同，處理規則也相同：
 * - 只取「一般」交易時段（盤後的結算價是 NULL）。
 * - 只取月契約 `yyyyMM`；週契約（`202611W4`）與價差（`202612/202701`）略過。
 * - 價格用「結算價」；結算價不是數字（NULL、-、空白）時改用「最後成交價」；兩個都不是數字就略過。
 */
object TaifexDailyReportParser {

    /** 一種格式的欄位名稱 */
    private class Columns(
        val date: String,
        val contract: String,
        val month: String,
        val last: String,
        val settlement: String,
        val session: String
    ) {
        val all get() = listOf(date, contract, month, last, settlement, session)
    }

    private val CSV_COLUMNS = Columns("日期", "契約代號", "到期月份(週別)", "最後成交價", "結算價", "交易時段")
    private val JSON_COLUMNS = Columns("Date", "Contract", "ContractMonth(Week)", "Last", "SettlementPrice", "TradingSession")

    private const val REGULAR_SESSION = "一般"
    private val MONTH_PATTERN = Regex("""\d{6}""")

    /** @throws IllegalArgumentException 格式無法辨識，或找不到必要的欄位（格式變了） */
    fun parse(text: String): List<TaifexDailyQuote> {
        val body = text.removePrefix("﻿").trimStart()
        if (body.isEmpty()) return emptyList()
        val columns = if (body.startsWith("[")) JSON_COLUMNS else CSV_COLUMNS
        val table = TaifexTableReader.read(body)
        if (table.isEmpty) return emptyList()
        columns.all.forEach { name ->
            require(name in table.fields) { "期交所回應的格式變了：找不到「$name」欄位" }
        }
        return table.rows.mapNotNull { toQuote(it, columns) }
    }


    private fun toQuote(row: Map<String, String>, c: Columns): TaifexDailyQuote? {
        if (row[c.session] != REGULAR_SESSION) return null
        val month = row[c.month] ?: return null
        if (!MONTH_PATTERN.matches(month)) return null
        val date = parseDate(row[c.date] ?: return null) ?: return null
        val settlement = priceTimes100(row[c.settlement])
        val price = settlement ?: priceTimes100(row[c.last]) ?: return null
        return TaifexDailyQuote(
            quoteCode = row[c.contract] ?: return null,
            contractMonth = month,
            priceTimes100 = price,
            isSettlement = settlement != null,
            tradingDate = date
        )
    }

    /** "84.4" → 8440；NULL、-、空白或負數 → null */
    private fun priceTimes100(text: String?): Long? {
        val value = text?.trim()?.replace(",", "")?.toBigDecimalOrNull() ?: return null
        if (value.signum() <= 0) return null
        return value.movePointRight(2).setScale(0, java.math.RoundingMode.HALF_UP).toLong()
    }

    /** "20261120" → 2026-11-20 */
    private fun parseDate(text: String): LocalDate? {
        if (text.length != 8 || !text.all { it.isDigit() }) return null
        return try {
            LocalDate(text.substring(0, 4).toInt(), text.substring(4, 6).toInt(), text.substring(6, 8).toInt())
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
