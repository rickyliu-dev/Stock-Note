package com.example.stock.core.domain.dataimport

import com.example.stock.core.domain.RecordedAmount
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.quote.TwSymbol
import kotlinx.datetime.LocalDate
import kotlin.math.abs

/**
 * 把 CSV 文字逐列轉成 [ImportedRow]（卡 2a）。純函式，不碰資料庫與 Android。
 *
 * 支援兩種格式，以標題列判斷：
 * - AI 格式（12 欄，[ImportFormat.AI_HEADER]）：給外部 AI 從截圖產生；沒有標題列時也當成這個格式。
 * - 本 App 匯出格式（14 欄，標題含 ID 或 ACCOUNTID）：其中的 ID、帳戶欄位忽略，帳戶在匯入畫面選。
 *
 * 每一列不是成功就是帶著原因的錯誤，不默默跳過；未知交易類型是錯誤，不再猜成買入。
 */
object ImportCsvParser {

    private const val AI_MAX_COLUMNS = 12
    private const val AI_MIN_COLUMNS = 6
    private const val APP_MAX_COLUMNS = 14
    private const val APP_MIN_COLUMNS = 8

    private val CASH_TYPES = setOf(TransactionType.DEPOSIT, TransactionType.WITHDRAW, TransactionType.ADJUSTMENT)

    fun parse(text: String, estimator: ImportFeeEstimator): List<ImportedRow> {
        // 行號從 1 起算；略過空白行，以及 AI 常加的 ``` 程式碼區塊標記
        val numbered = text.removePrefix("﻿").lines()
            .mapIndexed { index, line -> (index + 1) to line }
            .filter { (_, line) -> line.isNotBlank() && !line.trimStart().startsWith("```") }
        if (numbered.isEmpty()) return emptyList()

        val firstColumns = splitFlexible(numbered.first().second).map { it.trim().uppercase() }
        val isAppExport = "ID" in firstColumns || "ACCOUNTID" in firstColumns
        val hasHeader = isAppExport || firstColumns.firstOrNull() == "TYPE"
        val dataLines = if (hasHeader) numbered.drop(1) else numbered

        return dataLines.map { (lineNumber, line) ->
            try {
                parseLine(lineNumber, line, isAppExport, estimator)
            } catch (e: RowException) {
                ImportedRow.Invalid(lineNumber, line, e.reason)
            }
        }
    }

    private class RowException(val reason: String) : Exception(reason)

    private fun fail(reason: String): Nothing = throw RowException(reason)

    /** 依格式把欄位對到固定的名稱 */
    private class RawRow(columns: List<String>, isAppExport: Boolean) {
        private val cols = columns.map { it.trim() }
        private fun at(index: Int) = cols.getOrNull(index).orEmpty()

        val type = if (isAppExport) at(2) else at(0)
        val symbol = if (isAppExport) at(3) else at(1)
        val name = if (isAppExport) at(4) else at(2)
        val price = if (isAppExport) at(5) else at(3)
        val shares = if (isAppExport) at(6) else at(4)
        val date = if (isAppExport) at(7) else at(5)
        val fee = if (isAppExport) at(8) else at(6)
        val tax = if (isAppExport) at(9) else at(7)
        val note = if (isAppExport) at(10) else at(8)
        val dividend = if (isAppExport) at(11) else at(9)
        val total = if (isAppExport) at(12) else at(10)
        val participatingShares = if (isAppExport) at(13) else at(11)
    }

    private fun parseLine(
        lineNumber: Int,
        line: String,
        isAppExport: Boolean,
        estimator: ImportFeeEstimator
    ): ImportedRow {
        val columns = splitFlexible(line)
        val (min, max) = if (isAppExport) APP_MIN_COLUMNS to APP_MAX_COLUMNS else AI_MIN_COLUMNS to AI_MAX_COLUMNS
        if (columns.size !in min..max) {
            if (columns.size == 1) {
                fail("這一行找不到半形逗號分隔，請確認檔案是用半形逗號「,」分隔的 CSV")
            }
            fail("欄位數 ${columns.size}，應該是 $max（名稱或備註裡有逗號時要用雙引號包起來）")
        }
        val raw = RawRow(columns, isAppExport)

        val type = mapType(raw.type) ?: fail("不認得的交易類型「${raw.type}」")
        // 台股代號一律存純代號（0050.TW → 0050，雜項 13）
        val symbol = TwSymbol.normalize(raw.symbol)
        if (symbol.isBlank() && type !in CASH_TYPES) fail("股票代號是空白")
        if (type !in CASH_TYPES && symbol.length < 4 && symbol.all { it.isDigit() }) {
            fail("代號「$symbol」不到 4 碼，可能是在試算表裡被當成數字、掉了前導零（例如 0050 變成 50）；請把代號欄改成文字格式後重新匯出")
        }
        val date = parseDate(raw.date) ?: fail("日期「${raw.date}」格式不對，要是 yyyy-MM-dd")

        val price = number(raw.price, "價格") ?: 0.0
        val sharesValue = wholeNumber(raw.shares, "股數") ?: 0
        val feeInput = number(raw.fee, "手續費")
        val taxInput = number(raw.tax, "證交稅")
        // 台股的總額存到元（2026-12-31），跟核心算現金用的數字一樣
        val totalInput = number(raw.total, "總金額")?.let { RecordedAmount.normalize(symbol, it) }
        val dividendInput = number(raw.dividend, "股息") ?: 0.0
        val participatingInput = wholeNumber(raw.participatingShares, "參與股數") ?: 0

        if (price < 0) fail("價格不可以是負數")
        if ((feeInput ?: 0.0) < 0) fail("手續費不可以是負數")
        if ((taxInput ?: 0.0) < 0) fail("證交稅不可以是負數")
        if ((totalInput ?: 0.0) < 0) fail("總金額不可以是負數")

        var shares = sharesValue
        var fee = feeInput ?: 0.0
        var tax = taxInput ?: 0.0
        var feeEstimated = false
        var taxEstimated = false
        var feeFromTotal = false
        var taxFromTotal = false
        // 台股的成交金額先去掉小數，和新增紀錄的算法相同
        val subtotal = RecordedAmount.subtotal(symbol, price, shares)

        val total: Double = when (type) {
            TransactionType.BUY -> {
                if (price <= 0) fail("買入的價格要大於 0")
                if (shares <= 0) fail("買入的股數要大於 0")
                // 有填（含 0）就照填；沒填但有 total：從 total 反推實際手續費（2026-11-18 決定）；
                // 兩個都沒有才依目前設定補算
                if (feeInput == null) {
                    if (totalInput != null) {
                        fee = money(totalInput - subtotal)
                        if (fee < 0) fail("total ${raw.total} 比 價格 × 股數（${money(subtotal)}）還少，買入的總額應該包含手續費")
                        feeFromTotal = true
                    } else {
                        fee = estimator.estimateFee(subtotal)
                        feeEstimated = true
                    }
                }
                totalInput ?: RecordedAmount.normalize(symbol, subtotal + fee)
            }

            TransactionType.SELL -> {
                if (price <= 0) fail("賣出的價格要大於 0")
                if (shares <= 0) fail("賣出的股數要大於 0")
                if (totalInput != null && (feeInput == null || taxInput == null)) {
                    // 從 total 反推：實際扣掉的 = 價格 × 股數 − total，拆成稅與手續費
                    val deducted = money(subtotal - totalInput)
                    if (deducted < 0) fail("total ${raw.total} 比 價格 × 股數（${money(subtotal)}）還多，賣出的總額應該扣掉手續費與稅")
                    when {
                        feeInput == null && taxInput == null -> {
                            // 稅照規則算（不足時以實際扣除為上限），剩下的是手續費
                            tax = minOf(estimator.estimateTax(symbol, subtotal), deducted)
                            fee = money(deducted - tax)
                            feeFromTotal = true
                            taxFromTotal = true
                        }
                        feeInput == null -> {
                            fee = money(deducted - tax)
                            if (fee < 0) fail("證交稅比 價格 × 股數 − total 還多，請檢查 tax 或 total")
                            feeFromTotal = true
                        }
                        else -> {
                            tax = money(deducted - fee)
                            if (tax < 0) fail("手續費比 價格 × 股數 − total 還多，請檢查 fee 或 total")
                            taxFromTotal = true
                        }
                    }
                } else {
                    if (feeInput == null) {
                        fee = estimator.estimateFee(subtotal)
                        feeEstimated = true
                    }
                    if (taxInput == null) {
                        tax = estimator.estimateTax(symbol, subtotal)
                        taxEstimated = true
                    }
                }
                totalInput ?: RecordedAmount.normalize(symbol, subtotal - fee - tax)
            }

            TransactionType.DIVIDEND -> {
                val amount = totalInput ?: RecordedAmount.normalize(symbol, subtotal - fee)
                if (amount <= 0) fail("現金股息要填 total（實收金額），或 price 與 shares")
                amount
            }

            TransactionType.STOCK_DIVIDEND, TransactionType.SPLIT -> {
                if (shares <= 0) fail("${typeLabel(type)}的股數要大於 0")
                0.0
            }

            TransactionType.CAPITAL_REDUCTION -> {
                if (shares == 0) fail("減資要填減少的股數")
                // 核心以負數表示減少的股數；CSV 正負都接受
                shares = -abs(shares)
                totalInput ?: 0.0
            }

            TransactionType.DEPOSIT, TransactionType.WITHDRAW -> {
                val amount = totalInput ?: price
                if (amount <= 0) fail("${typeLabel(type)}要填 total（金額）")
                amount
            }

            TransactionType.ADJUSTMENT -> {
                totalInput ?: (if (raw.price.isNotBlank()) price else fail("調整要填 total（調整後的現金餘額）"))
            }
        }

        val participatingShares = if (
            participatingInput == 0 && (type == TransactionType.STOCK_DIVIDEND || type == TransactionType.SPLIT)
        ) {
            shares
        } else {
            participatingInput
        }

        val item = TransactionItem(
            id = 0L,
            type = type,
            symbol = symbol,
            name = raw.name,
            price = price,
            shares = shares,
            date = date,
            fee = fee,
            tax = tax,
            note = raw.note,
            dividend = if (type == TransactionType.DIVIDEND && dividendInput == 0.0) subtotal else dividendInput,
            total = total,
            participatingShares = participatingShares
        )
        return ImportedRow.Valid(lineNumber, item, feeEstimated, taxEstimated, feeFromTotal, taxFromTotal)
    }

    /** 金額四捨五入到小數兩位，避免 22974 − 153.1 × 150 這類浮點誤差留下 9.000000000002 */
    private fun money(value: Double): Double =
        java.math.BigDecimal.valueOf(value).setScale(2, java.math.RoundingMode.HALF_UP).toDouble()

    /** 空白 → null；千分位逗號照常接受（2026-11-18 決定）；不是數字 → 錯誤 */
    private fun number(text: String, label: String): Double? {
        val cleaned = text.replace(",", "").trim()
        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull() ?: fail("$label「$text」不是數字")
    }

    private fun wholeNumber(text: String, label: String): Int? {
        val value = number(text, label) ?: return null
        if (value != Math.floor(value) || abs(value) > Int.MAX_VALUE) fail("$label「$text」要是整數")
        return value.toInt()
    }

    private fun parseDate(text: String): LocalDate? {
        if (text.isBlank()) return null
        val datePart = text.trim().replace("/", "-").substringBefore(" ").substringBefore("T")
        val parts = datePart.split("-")
        if (parts.size != 3) return null
        return try {
            LocalDate(parts[0].toInt(), parts[1].toInt(), parts[2].toInt())
        } catch (e: Exception) {
            null
        }
    }

    /** 規格列出的交易類型（中文或英文代碼）；其他一律回傳 null */
    fun mapType(text: String): TransactionType? = when (text.trim().uppercase()) {
        "買入", "買進", "BUY" -> TransactionType.BUY
        "賣出", "SELL" -> TransactionType.SELL
        "現金股息", "股息", "DIVIDEND" -> TransactionType.DIVIDEND
        "股票股利", "配股", "STOCK_DIVIDEND" -> TransactionType.STOCK_DIVIDEND
        "股票分割", "分割", "SPLIT" -> TransactionType.SPLIT
        "減資", "CAPITAL_REDUCTION" -> TransactionType.CAPITAL_REDUCTION
        "入金", "DEPOSIT" -> TransactionType.DEPOSIT
        "出金", "WITHDRAW" -> TransactionType.WITHDRAW
        "調整", "ADJUSTMENT" -> TransactionType.ADJUSTMENT
        else -> null
    }

    private fun typeLabel(type: TransactionType) = type.label

    /**
     * 切欄位，並容忍幾種常見的「存檔或傳送過程被改掉」的情況（2026-11-18 實機發現每一行都只有 1 欄）：
     * - 整行被一組雙引號包住（例如從試算表或文件貼上後另存）：拿掉外層引號再切。
     * - 用 Tab 分隔（從試算表複製貼上）。
     * - 用全形逗號「，」分隔。
     * 一般的半形逗號 CSV 照原本的規則切。
     */
    private fun splitFlexible(line: String): List<String> {
        val columns = splitCsvLine(line)
        if (columns.size > 1) return columns

        val trimmed = line.trim()
        if (trimmed.length >= 2 && trimmed.startsWith('"') && trimmed.endsWith('"')) {
            val unwrapped = splitCsvLine(trimmed.substring(1, trimmed.length - 1).replace("\"\"", "\""))
            if (unwrapped.size > 1) return unwrapped
        }
        if ('\t' in line) return line.split('\t')
        if ('，' in line) return splitCsvLine(line.replace('，', ','))
        return columns
    }

    /** 以逗號切欄位；雙引號內的逗號不切，兩個連續雙引號代表一個雙引號字元 */
    private fun splitCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            when {
                ch == '"' && inQuotes && i + 1 < line.length && line[i + 1] == '"' -> {
                    current.append('"')
                    i++
                }
                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    result += current.toString()
                    current.clear()
                }
                else -> current.append(ch)
            }
            i++
        }
        result += current.toString()
        return result
    }
}
