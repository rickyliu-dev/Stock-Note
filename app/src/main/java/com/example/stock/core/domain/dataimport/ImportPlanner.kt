package com.example.stock.core.domain.dataimport

import com.example.stock.core.domain.model.TransactionItem

/**
 * 決定要寫入哪些交易（卡 2a）：成功的列、沒被排除的，依檔案順序，帳戶設成匯入畫面選的帳戶。
 * 依檔案順序很重要：同一天的多筆交易，計算時依「日期＋id」排序，寫入順序就是 id 的順序。
 */
object ImportPlanner {

    fun itemsToImport(rows: List<ImportedRow>, excludedLines: Set<Int>, accountId: Long): List<TransactionItem> =
        rows
            .filterIsInstance<ImportedRow.Valid>()
            .filter { it.lineNumber !in excludedLines }
            .sortedBy { it.lineNumber }
            .map { it.item.copy(id = 0L, accountId = accountId) }
}
