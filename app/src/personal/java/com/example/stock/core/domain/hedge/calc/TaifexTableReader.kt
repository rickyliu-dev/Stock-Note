package com.example.stock.core.domain.hedge.calc

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * 把期交所 OpenAPI 的回應讀成「欄位名稱 → 值」的列（卡 3-6、卡 30 共用）。
 *
 * 同一個網址實測會回 JSON 或 CSV（2026-11-21 早上 CSV、晚上 JSON，送什麼 Accept 都一樣，推測是 Cloudflare 快取），兩種都接受：
 * - JSON：物件陣列，欄位名是英文；只取字串值。
 * - CSV：UTF-8（可能有 BOM），第一列是標題；欄位裡沒有逗號，直接切。欄位數不足的列略過。
 */
object TaifexTableReader {

    /** 欄位名稱（CSV 的標題、JSON 第一個物件的鍵）與每一列的值 */
    class Table(val fields: Set<String>, val rows: List<Map<String, String>>) {
        val isEmpty: Boolean get() = fields.isEmpty() && rows.isEmpty()

        /** 依序找第一個存在的欄位名稱（同一個欄位在 JSON 與 CSV 的名稱不同） */
        fun firstField(vararg candidates: String): String? = candidates.firstOrNull { it in fields }
    }

    /** @throws IllegalArgumentException 開頭是 `[` 但不是 JSON 陣列 */
    fun read(text: String): Table {
        val body = text.removePrefix("﻿").trimStart()
        if (body.isEmpty()) return Table(emptySet(), emptyList())
        return if (body.startsWith("[")) jsonTable(body) else csvTable(body)
    }

    private fun csvTable(body: String): Table {
        val lines = body.lines().filter { it.isNotBlank() }
        val header = lines.first().split(',').map { it.trim() }
        val rows = lines.drop(1).mapNotNull { line ->
            val cols = line.split(',').map { it.trim() }
            if (cols.size < header.size) null else header.zip(cols).toMap()
        }
        return Table(header.toSet(), rows)
    }

    private fun jsonTable(body: String): Table {
        val array = try {
            Json.parseToJsonElement(body) as? JsonArray
        } catch (e: SerializationException) {
            null
        } ?: throw IllegalArgumentException("期交所回應的格式變了：不是 JSON 陣列")
        val rows = array.mapNotNull { item ->
            (item as? JsonObject)?.mapNotNull { (key, value) ->
                (value as? JsonPrimitive)?.takeIf { it.isString }?.let { key to it.content.trim() }
            }?.toMap()
        }
        return Table(rows.firstOrNull()?.keys.orEmpty(), rows)
    }
}
