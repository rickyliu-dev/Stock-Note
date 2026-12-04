package com.example.stock.core.data.quote

import com.example.stock.core.domain.market.MarketDataFormatException
import com.example.stock.core.domain.quote.LastTradeSource
import com.example.stock.core.domain.quote.MisQuote
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** 解析 MIS 的 getStockInfo 回應（docs/市場資料後端規格.md 第六節）。純函式，價格不經過 Double */
object MisQuoteParser {

    private const val OK = "0000"
    private const val TRIAL = "1"

    fun parse(text: String): List<MisQuote> = try {
        // 回應開頭有一串換行
        val root = requireNotNull(Json.parseToJsonElement(text.trim()) as? JsonObject) { "不是物件" }
        val code = root.text("rtcode")
        require(code == OK) { "rtcode 是 $code" }
        val items = requireNotNull(root["msgArray"] as? JsonArray) { "找不到 msgArray" }
        items.mapNotNull { (it as? JsonObject)?.let(::toQuote) }
    } catch (e: IllegalArgumentException) {
        throw MarketDataFormatException("MIS 回應的格式不符：${e.message}", e)
    }

    /** 前綴錯誤或無效代號會回 c 為空字串的佔位物件，略過 */
    private fun toQuote(item: JsonObject): MisQuote? {
        val symbol = item.text("c")?.takeIf { it.isNotBlank() } ?: return null
        val isTrial = item.text("ts") == TRIAL
        // 試撮時的 z 不是成交，但 trade 仍是當天最後一筆真正的成交
        val current = if (isTrial) null else price(item.text("z"))
        val last = if (current == null) lastTrade(item) else null
        return MisQuote(
            symbol = symbol,
            date = date(requireNotNull(item.text("d")) { "$symbol 沒有日期" }),
            lastPrice = current ?: last,
            previousClose = price(item.text("y")),
            bestBid = firstLevel(item.text("b")),
            bestAsk = firstLevel(item.text("a")),
            dataTime = item.text("tlong")?.toLongOrNull(),
            isTrial = isTrial,
            lastPriceTime = if (last != null) (item["trade"] as? JsonObject)?.text("t") else item.text("t"),
            lastPriceSource = if (last != null) LastTradeSource.LAST else LastTradeSource.CURRENT
        )
    }

    /**
     * z 是 "-" 時，當天最後一筆成交在 trade.z。
     * 剛開盤時 trade 可能還是前一天的：必須落在今天的最高、最低價之間才採用（今天還沒成交時沒有最高、最低價）。
     */
    private fun lastTrade(item: JsonObject): BigDecimal? {
        val trade = price((item["trade"] as? JsonObject)?.text("z")) ?: return null
        val high = price(item.text("h")) ?: return null
        val low = price(item.text("l")) ?: return null
        return trade.takeIf { it in low..high }
    }

    private fun JsonObject.text(name: String): String? = (this[name] as? JsonPrimitive)?.takeIf { it.isString }?.content

    /** 五檔用底線分隔，取第一檔 */
    private fun firstLevel(text: String?): BigDecimal? = price(text?.substringBefore('_'))

    /** yyyyMMdd */
    private fun date(text: String): LocalDate {
        require(text.length == 8) { "日期格式不符：$text" }
        return LocalDate(text.substring(0, 4).toInt(), text.substring(4, 6).toInt(), text.substring(6, 8).toInt())
    }

    /** "-"、空白、0 或負數都當成沒有價格 */
    private fun price(text: String?): BigDecimal? = text?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }
}
