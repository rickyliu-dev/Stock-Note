package com.example.stock.core.domain.hedge.calc

import java.math.BigDecimal

/**
 * 把使用者輸入的小數文字轉成 ×100 的整數：102.5 → 10250、0.9 → 90。
 * 用 BigDecimal 轉換，不經過 Double。
 */
object Times100Parser {

    // 最多 12 位整數、最多兩位小數；允許千分位逗號
    private val PATTERN = Regex("""\d{1,12}(\.\d{1,2})?""")

    /** @return 不是數字、是負數、或小數超過兩位時回傳 null */
    fun parse(text: String): Long? {
        val cleaned = text.trim().replace(",", "")
        if (!PATTERN.matches(cleaned)) return null
        return BigDecimal(cleaned).movePointRight(2).toLong()
    }
}
