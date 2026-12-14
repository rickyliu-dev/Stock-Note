package com.example.stock.feature.hedge.common

import com.example.stock.core.domain.hedge.calc.Times100Parser
import com.example.stock.core.domain.hedge.model.HedgeInputException

/**
 * 把輸入欄位的文字轉成數字。格式不對時丟出 HedgeInputException，訊息直接顯示在對話框裡。
 * 數值範圍（例如口數 > 0）由 UseCase 檢查，這裡只管「是不是數字」。
 */
object HedgeInputParser {

    /** 整數金額或口數；允許千分位逗號，空白視為 [emptyAs]（null 代表必填） */
    fun wholeNumber(text: String, label: String, emptyAs: Long? = null): Long {
        val cleaned = text.trim().replace(",", "")
        if (cleaned.isEmpty() && emptyAs != null) return emptyAs
        return cleaned.toLongOrNull()?.takeIf { it >= 0L && cleaned.length <= 15 }
            ?: throw HedgeInputException("${label}要是整數")
    }

    /** 可以是負數的整數金額（卡 57 的淨已實現損益）；允許千分位逗號與前面的 +／− */
    fun signedWholeNumber(text: String, label: String): Long {
        val cleaned = text.trim().replace(",", "").replace("−", "-")
        return cleaned.toLongOrNull()?.takeIf { cleaned.length <= 16 }
            ?: throw HedgeInputException("${label}要是整數，虧損填負數")
    }

    /** 價格（最多兩位小數）→ ×100 的整數 */
    fun priceTimes100(text: String, label: String): Long =
        Times100Parser.parse(text) ?: throw HedgeInputException("${label}要是數字，最多兩位小數")

    /** 稅率百分比 → 百萬分之幾（卡 31）：輸入 0.002 → 20；最多四位小數 */
    fun percentToPpm(text: String, label: String): Long {
        val cleaned = text.trim()
        val value = cleaned.toBigDecimalOrNull()?.takeIf { it.signum() >= 0 && cleaned.length <= 12 }
            ?: throw HedgeInputException("${label}要是數字")
        return try {
            value.movePointRight(4).longValueExact()
        } catch (e: ArithmeticException) {
            throw HedgeInputException("${label}最多四位小數（例如 0.002）")
        }
    }

    /** 百分比（最多兩位小數）→ bp：輸入 25 → 2500 */
    fun percentToBp(text: String, label: String): Long =
        Times100Parser.parse(text) ?: throw HedgeInputException("${label}要是數字，最多兩位小數")
}
