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

    /**
     * 平倉時賣方、買方兩腳的損益相加成淨已實現損益（卡 57，2026-12-18）。
     * 期貨商把兩腳分開給，Call、Put 都一樣；其中一格空白當 0，兩格都空白要擋。
     */
    fun legPnlSum(sellText: String, buyText: String): Long {
        val sellBlank = sellText.isBlank()
        val buyBlank = buyText.isBlank()
        if (sellBlank && buyBlank) throw HedgeInputException("平倉要填賣方損益和買方損益（抄期貨商，已扣手續費稅；虧損填負數）")
        val sell = if (sellBlank) 0L else signedWholeNumber(sellText, "賣方損益")
        val buy = if (buyBlank) 0L else signedWholeNumber(buyText, "買方損益")
        return sell + buy
    }

    /** 對話框預覽用：兩格加總，還沒填或格式不對時回 null，不丟例外 */
    fun legPnlSumOrNull(sellText: String, buyText: String): Long? =
        try {
            legPnlSum(sellText, buyText)
        } catch (e: HedgeInputException) {
            null
        }

    /** 「±」按鈕：前面有負號就拿掉，沒有就加上（有些數字鍵盤打不出負號） */
    fun flipSign(text: String): String {
        val trimmed = text.trim()
        return when {
            trimmed.startsWith("-") || trimmed.startsWith("−") -> trimmed.drop(1)
            trimmed.startsWith("+") -> "-" + trimmed.drop(1)
            else -> "-$trimmed"
        }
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
