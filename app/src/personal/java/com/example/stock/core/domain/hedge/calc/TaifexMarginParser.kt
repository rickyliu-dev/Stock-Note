package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.TaifexMargin
import kotlinx.datetime.LocalDate

/**
 * 解析期交所 OpenAPI 的保證金一覽表（卡 30）：
 * `SingleStockFuturesETFMargining`、`IndexFuturesAndOptionsMargining`（一般個股期貨的表只有比例、沒有金額，不用）。
 *
 * 2026-11-22 實測兩張表都是 JSON，欄位 `Contract`、`InitialMargin`、`Date`（另有結算、維持保證金等，不用）。
 * 回應有 `Vary: Accept`，可能和日行情一樣有時回 CSV；CSV 的中文標題沒實測過，先接受幾個可能的名稱，
 * 都找不到就丟出錯誤，畫面會顯示「格式變了」，不會默默回傳空清單。
 */
object TaifexMarginParser {

    private val CONTRACT = arrayOf("Contract", "契約", "契約代號", "商品別", "商品名稱")
    private val INITIAL_MARGIN = arrayOf("InitialMargin", "原始保證金")
    private val DATE = arrayOf("Date", "日期")

    /** @throws IllegalArgumentException 找不到必要的欄位（格式變了） */
    fun parse(text: String): List<TaifexMargin> {
        val table = TaifexTableReader.read(text)
        if (table.isEmpty) return emptyList()
        val contract = require(table, CONTRACT)
        val initial = require(table, INITIAL_MARGIN)
        val date = require(table, DATE)
        return table.rows.mapNotNull { row ->
            val name = row[contract]?.trim()?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            // 原始保證金是正整數元；選擇權風險保證金的 C 值等可能是 0，略過
            val margin = row[initial]?.replace(",", "")?.trim()?.toLongOrNull()?.takeIf { it > 0L } ?: return@mapNotNull null
            val day = parseDate(row[date].orEmpty()) ?: return@mapNotNull null
            TaifexMargin(contract = name, initialMargin = margin, date = day)
        }
    }

    private fun require(table: TaifexTableReader.Table, candidates: Array<String>): String =
        requireNotNull(table.firstField(*candidates)) { "期交所回應的格式變了：找不到「${candidates.first()}」欄位" }

    /** "20261120" → 2026-11-20 */
    private fun parseDate(text: String): LocalDate? {
        val digits = text.trim()
        if (digits.length != 8 || !digits.all { it.isDigit() }) return null
        return try {
            LocalDate(digits.substring(0, 4).toInt(), digits.substring(4, 6).toInt(), digits.substring(6, 8).toInt())
        } catch (e: IllegalArgumentException) {
            null
        }
    }
}
