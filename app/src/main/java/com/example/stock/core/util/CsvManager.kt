package com.example.stock.core.util

import com.example.stock.core.domain.model.TransactionItem

/**
 * 處理 CSV 匯出的工具類（匯入改走 core/domain/dataimport 的預覽匯入）
 */
object CsvManager {

    // 定義匯出時的標準 Header (包含所有 14 個欄位)
    private val EXPORT_HEADER = listOf("ID", "AccountId", "Type", "Symbol", "Name", "Price", "Shares", "Date", "Fee", "Tax", "Note", "Dividend", "Total", "ParticipatingShares")

    /**
     * 將交易紀錄匯出為 CSV 字串
     */
    fun exportToCsv(items: List<TransactionItem>): String {
        val sb = StringBuilder()
        sb.append(EXPORT_HEADER.joinToString(",")).append("\n")
        
        items.forEach { item ->
            val row = listOf(
                item.id,
                item.accountId,
                item.type.name,
                item.symbol,
                "\"${item.name.replace("\"", "\"\"")}\"", // 處理名稱含引號或逗號
                item.price,
                item.shares,
                item.date.toString(),
                item.fee,
                item.tax,
                "\"${item.note.replace("\"", "\"\"")}\"",
                item.dividend,
                item.total,
                item.participatingShares
            )
            sb.append(row.joinToString(",")).append("\n")
        }
        return sb.toString()
    }
}
