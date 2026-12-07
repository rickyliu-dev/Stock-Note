package com.example.stock.feature.setting.dataimport

import com.example.stock.core.domain.model.Account
import com.example.stock.core.domain.dataimport.ImportSymbolSummary
import com.example.stock.core.domain.dataimport.ImportedRow

/**
 * 預覽匯入畫面的狀態（卡 2a）。
 *
 * @param duplicateLines 疑似重複的行號（預設排除）
 * @param excludedLines 目前不匯入的行號（疑似重複 ＋ 使用者手動排除 − 使用者手動勾回）
 * @param summaries 這批出現的每個代號匯入後的持股、平均成本、已實現損益、累計股息
 */
data class ImportPreviewUiState(
    val accounts: List<Account> = emptyList(),
    val selectedAccountId: Long? = null,
    val fileName: String? = null,
    val isLoading: Boolean = false,
    val loadError: String? = null,
    val rows: List<ImportedRow> = emptyList(),
    val duplicateLines: Set<Int> = emptySet(),
    val excludedLines: Set<Int> = emptySet(),
    val summaries: List<ImportSymbolSummary> = emptyList(),
    val isImporting: Boolean = false
) {
    val validRows: List<ImportedRow.Valid> get() = rows.filterIsInstance<ImportedRow.Valid>()
    val errorCount: Int get() = rows.count { it is ImportedRow.Invalid }
    val importCount: Int get() = validRows.count { it.lineNumber !in excludedLines }

    /** 全部是錯誤列、或全部被排除時不能匯入 */
    val canImport: Boolean get() = importCount > 0 && selectedAccountId != null && !isImporting && !isLoading
}
