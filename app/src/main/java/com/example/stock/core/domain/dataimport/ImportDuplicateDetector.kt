package com.example.stock.core.domain.dataimport

import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import kotlinx.datetime.LocalDate

/**
 * 找出疑似重複的列（卡 2a）：「日期、代號、類型、股數、價格」都相同，
 * 對象是目標帳戶既有的交易，以及同一個檔案裡較早出現的列（第一次出現的不算重複）。
 *
 * 同一天同價買兩次確實可能，所以只是「疑似」：預設不匯入，使用者可以勾回來。
 */
object ImportDuplicateDetector {

    private data class Key(
        val date: LocalDate,
        val symbol: String,
        val type: TransactionType,
        val shares: Int,
        val price: Double
    )

    private fun TransactionItem.key() = Key(date, symbol.trim().uppercase(), type, shares, price)

    /** @return 疑似重複的行號 */
    fun find(existing: List<TransactionItem>, rows: List<ImportedRow>): Set<Int> {
        val seen = existing.map { it.key() }.toMutableSet()
        val duplicates = mutableSetOf<Int>()
        for (row in rows) {
            if (row !is ImportedRow.Valid) continue
            val key = row.item.key()
            if (!seen.add(key)) duplicates += row.lineNumber
        }
        return duplicates
    }
}
