package com.example.stock.feature.swing.common

import com.example.stock.core.domain.swing.model.SwingInputException
import java.math.BigDecimal

/**
 * 把輸入欄位的文字轉成數字（卡 41）。格式不對時丟出 SwingInputException，訊息直接顯示在畫面上。
 * 數值範圍由 UseCase 檢查，這裡只管「是不是數字」。
 */
object SwingInputParser {

    private const val MAX_LENGTH = 15

    /** 整數金額（元），可為負數（例如當季新投入資金）；允許千分位逗號 */
    fun money(text: String, label: String): Long {
        val cleaned = text.trim().replace(",", "")
        return cleaned.toLongOrNull()?.takeIf { cleaned.length <= MAX_LENGTH }
            ?: throw SwingInputException("${label}要是整數")
    }

    /** 價格（最多兩位小數）→ ×100 的整數；空白代表沒有資料（null） */
    fun optionalPriceTimes100(text: String, label: String): Long? {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) return null
        return twoDecimals(cleaned) ?: throw SwingInputException("${label}要是數字，最多兩位小數")
    }

    /** 百分比（最多兩位小數）→ bp：輸入 50 → 5000 */
    fun percentToBp(text: String, label: String): Long =
        twoDecimals(text.trim()) ?: throw SwingInputException("${label}要是數字，最多兩位小數")

    private fun twoDecimals(text: String): Long? {
        val value = text.toBigDecimalOrNull()?.takeIf { text.length <= MAX_LENGTH } ?: return null
        return try {
            value.movePointRight(2).longValueExact()
        } catch (e: ArithmeticException) {
            null
        }
    }

    /** 顯示用：bp → 百分比文字（5000 → "50"） */
    fun bpToPercentText(bp: Long): String = BigDecimal(bp).movePointLeft(2).stripTrailingZeros().toPlainString()

    /** 顯示用：×100 價格 → 文字（10935 → "109.35"）；null → 空白 */
    fun priceText(priceTimes100: Long?): String =
        priceTimes100?.let { BigDecimal(it).movePointLeft(2).toPlainString() } ?: ""
}
