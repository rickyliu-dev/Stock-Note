package com.example.stock.core.data.hedge

import java.math.BigDecimal
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 解析證交所 MIS getStockInfo 的加權指數（ex_ch=tse_t00.tw）回應（避險頁改版，2026-12-15）。純函式，數字不經過 Double。
 * z 是最新指數；還沒有今天的指數（z 是 "-"）時用 y（昨收）。
 */
object TaiexIndexParser {

    data class Parsed(val value: BigDecimal, val quoteTime: String?, val isPreviousClose: Boolean)

    /** @throws IllegalArgumentException 格式不符或沒有指數 */
    fun parse(text: String): Parsed {
        val root = requireNotNull(Json.parseToJsonElement(text.trim()) as? JsonObject) { "不是物件" }
        require(root.text("rtcode") == "0000") { "rtcode 是 ${root.text("rtcode")}" }
        val item = requireNotNull((root["msgArray"] as? JsonArray)?.firstOrNull() as? JsonObject) { "沒有指數資料" }
        val current = number(item.text("z"))
        val value = current ?: requireNotNull(number(item.text("y"))) { "沒有指數也沒有昨收" }
        return Parsed(value = value, quoteTime = time(item.text("d"), item.text("t")), isPreviousClose = current == null)
    }

    private fun JsonObject.text(name: String): String? = (this[name] as? JsonPrimitive)?.takeIf { it.isString }?.content

    /** "-"、空白、0 或負數都當成沒有 */
    private fun number(text: String?): BigDecimal? = text?.replace(",", "")?.toBigDecimalOrNull()?.takeIf { it.signum() > 0 }

    /** d = yyyyMMdd、t = HH:mm:ss → 「12/14 13:33」 */
    private fun time(date: String?, time: String?): String? {
        if (date == null || date.length != 8) return null
        val day = "${date.substring(4, 6).toInt()}/${date.substring(6, 8).toInt()}"
        return if (time != null && time.length >= 5) "$day ${time.substring(0, 5)}" else day
    }
}
