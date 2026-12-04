package com.example.stock.core.data.market

import com.example.stock.core.domain.market.DailyClose
import com.example.stock.core.domain.market.DailyCloseTable
import com.example.stock.core.domain.market.ExRight
import com.example.stock.core.domain.market.ExRightType
import com.example.stock.core.domain.market.MarketBoard
import com.example.stock.core.domain.market.MarketDataFormatException
import com.example.stock.core.domain.market.MarketMeta
import com.example.stock.core.domain.market.MarketSymbol
import com.example.stock.core.domain.market.UnsupportedSchemaException
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 解析後端的靜態 JSON（docs/市場資料後端規格.md 第五節）。純函式。
 * 用 kotlinx.serialization 而不是 org.json：前者保留數字的原始文字，可以直接轉 BigDecimal；org.json 會先變成 Double。
 */
object MarketDataParser {

    const val SUPPORTED_SCHEMA = 1

    fun meta(text: String): MarketMeta = parse("meta", text) { root ->
        val json = root.asObject()
        // 先看版本：版本不對時其他欄位可能已經改了，不可以先讀
        val schema = json.field("schema").asNumber().intValueExact()
        if (schema != SUPPORTED_SCHEMA) throw UnsupportedSchemaException(schema)
        MarketMeta(
            schema = schema,
            lastTradingDay = json.field("lastTradingDay").asDate(),
            datasets = json.field("datasets").asObject().mapValues { it.value.asDate() }
        )
    }

    fun tradingDays(text: String): List<LocalDate> = parse("trading-days", text) { root ->
        root.asArray().map { it.asDate() }
    }

    fun symbols(text: String): Map<String, MarketSymbol> = parse("symbols", text) { root ->
        root.asObject().mapValues { (_, value) ->
            val item = value.asObject()
            MarketSymbol(name = item.field("n").asText(), board = board(item.field("m").asText()))
        }
    }

    fun close(text: String): DailyCloseTable = parse("close", text) { root ->
        val json = root.asObject()
        val fields = json.field("fields").asArray().map { it.asText() }
        fun indexOf(name: String) = fields.indexOf(name).also { require(it >= 0) { "找不到欄位 $name" } }
        val o = indexOf("o")
        val h = indexOf("h")
        val l = indexOf("l")
        val c = indexOf("c")
        val ch = indexOf("ch")
        val v = indexOf("v")
        val s = indexOf("s")
        val quotes = json.field("q").asObject().mapValues { (symbol, value) ->
            val row = value.asArray()
            require(row.size == fields.size) { "$symbol 的欄位數不符" }
            DailyClose(
                open = row[o].asNumberOrNull(),
                high = row[h].asNumberOrNull(),
                low = row[l].asNumberOrNull(),
                close = row[c].asNumberOrNull(),
                change = row[ch].asNumberOrNull(),
                volume = row[v].asNumber().longValueExact(),
                stale = row[s].asNumber().intValueExact() == 1
            )
        }
        DailyCloseTable(json.field("date").asDate(), quotes)
    }

    fun exright(text: String): List<ExRight> = parse("exright", text) { root ->
        root.asArray().map { element ->
            val item = element.asObject()
            val type = item.field("type").asText()
            ExRight(
                date = item.field("date").asDate(),
                symbol = item.field("code").asText(),
                board = board(item.field("m").asText()),
                type = requireNotNull(ExRightType.entries.find { it.code == type }) { "不認得的除權息類型 $type" },
                cash = item.field("cash").asNumberOrNull(),
                stockPer1000 = item.field("stockPer1000").asNumberOrNull(),
                prevClose = item.field("prevClose").asNumberOrNull(),
                refPrice = item.field("refPrice").asNumberOrNull()
            )
        }
    }

    // SerializationException、NumberFormatException、日期格式錯誤都是 IllegalArgumentException
    private fun <T> parse(name: String, text: String, block: (JsonElement) -> T): T = try {
        block(Json.parseToJsonElement(text))
    } catch (e: IllegalArgumentException) {
        throw MarketDataFormatException("市場資料 $name 的格式不符：${e.message}", e)
    } catch (e: ArithmeticException) {
        throw MarketDataFormatException("市場資料 $name 的數字不符：${e.message}", e)
    }

    private fun board(code: String): MarketBoard =
        requireNotNull(MarketBoard.entries.find { it.code == code }) { "不認得的市場 $code" }

    private fun JsonObject.field(name: String): JsonElement =
        requireNotNull(this[name]) { "找不到欄位 $name" }

    private fun JsonElement.asObject(): JsonObject = requireNotNull(this as? JsonObject) { "不是物件" }

    private fun JsonElement.asArray(): JsonArray = requireNotNull(this as? JsonArray) { "不是陣列" }

    /** 代號一律是字串：數字型的代號會掉前面的 0，直接拒絕 */
    private fun JsonElement.asText(): String =
        requireNotNull((this as? JsonPrimitive)?.takeIf { it.isString }) { "不是字串" }.content

    private fun JsonElement.asDate(): LocalDate = LocalDate.parse(asText())

    private fun JsonElement.asNumber(): BigDecimal =
        requireNotNull((this as? JsonPrimitive)?.takeIf { !it.isString && it !is JsonNull }) { "不是數字" }.content.toBigDecimal()

    private fun JsonElement.asNumberOrNull(): BigDecimal? = if (this is JsonNull) null else asNumber()
}
