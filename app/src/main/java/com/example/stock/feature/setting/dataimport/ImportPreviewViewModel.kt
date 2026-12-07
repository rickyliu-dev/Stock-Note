package com.example.stock.feature.setting.dataimport

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.domain.dataimport.BuildImportSummaryUseCase
import com.example.stock.core.domain.dataimport.ImportDuplicateDetector
import com.example.stock.core.domain.dataimport.ImportPlanner
import com.example.stock.core.domain.dataimport.ParseImportCsvUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * 預覽匯入（卡 2a）：選檔 → 逐列解析 → 預覽（錯誤、疑似重複、匯入後持股）→ 選帳戶 → 確認後一次寫入。
 */
@HiltViewModel
class ImportPreviewViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val settingsRepository: SettingsRepository,
    private val parseImportCsv: ParseImportCsvUseCase,
    private val buildImportSummary: BuildImportSummaryUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImportPreviewUiState())
    val uiState: StateFlow<ImportPreviewUiState> = _uiState.asStateFlow()

    // 使用者手動排除／勾回的行號；疑似重複預設排除（2026-11-18 決定），勾回的以使用者為準
    private var manualExcluded = setOf<Int>()
    private var manualIncluded = setOf<Int>()
    private var refreshJob: Job? = null

    init {
        // 預設帶入目前帳戶（2026-11-18 決定），可以改
        viewModelScope.launch {
            val currentId = settingsRepository.currentAccountIdFlow.first()
            _uiState.update { it.copy(selectedAccountId = it.selectedAccountId ?: currentId) }
        }
        transactionRepository.allAccounts
            .onEach { accounts ->
                _uiState.update { state ->
                    val selected = state.selectedAccountId?.takeIf { id -> accounts.any { it.id == id } }
                        ?: accounts.firstOrNull()?.id
                    state.copy(accounts = accounts, selectedAccountId = selected)
                }
                refresh()
            }
            .launchIn(viewModelScope)
    }

    fun loadFile(contentResolver: ContentResolver, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadError = null) }
            try {
                val text = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                } ?: throw IllegalStateException("讀不到檔案")
                val rows = parseImportCsv(text)
                manualExcluded = emptySet()
                manualIncluded = emptySet()
                _uiState.update {
                    it.copy(
                        fileName = uri.lastPathSegment,
                        rows = rows,
                        isLoading = false,
                        loadError = if (rows.isEmpty()) "檔案裡沒有任何資料列" else null
                    )
                }
                refresh()
            } catch (e: Exception) {
                _uiState.update { it.copy(isLoading = false, loadError = "讀取檔案失敗：${e.localizedMessage}") }
            }
        }
    }

    fun selectAccount(accountId: Long) {
        _uiState.update { it.copy(selectedAccountId = accountId) }
        refresh()
    }

    /** 勾選／取消勾選某一列要不要匯入（錯誤列不能勾） */
    fun toggleRow(lineNumber: Int) {
        if (lineNumber in _uiState.value.excludedLines) {
            manualExcluded = manualExcluded - lineNumber
            manualIncluded = manualIncluded + lineNumber
        } else {
            manualIncluded = manualIncluded - lineNumber
            manualExcluded = manualExcluded + lineNumber
        }
        refresh()
    }

    /** 確認後一次寫入；成功後切到目標帳戶，由 [onDone] 回到首頁 */
    fun commit(onDone: (count: Int) -> Unit) {
        val state = _uiState.value
        val accountId = state.selectedAccountId ?: return
        if (!state.canImport) return
        viewModelScope.launch {
            _uiState.update { it.copy(isImporting = true) }
            try {
                val items = ImportPlanner.itemsToImport(state.rows, state.excludedLines, accountId)
                // 單一 DAO 呼叫，Room 會包在同一個 transaction 裡：全部成功或全部不寫
                transactionRepository.upsertTransactions(items)
                settingsRepository.setCurrentAccountId(accountId)
                onDone(items.size)
            } catch (e: Exception) {
                _uiState.update { it.copy(isImporting = false, loadError = "匯入失敗，沒有寫入任何資料：${e.localizedMessage}") }
            }
        }
    }

    /** 帳戶、檔案、勾選改變時重算疑似重複與匯入後的每檔結果 */
    private fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            val state = _uiState.value
            val accountId = state.selectedAccountId ?: return@launch
            if (state.rows.isEmpty()) return@launch

            val existing = transactionRepository.transactionsByAccount(accountId).first()
            val duplicates = ImportDuplicateDetector.find(existing, state.rows)
            val excluded = (duplicates + manualExcluded) - manualIncluded
            val toImport = ImportPlanner.itemsToImport(state.rows, excluded, accountId)
            val method = settingsRepository.costBasisMethodFlow.first()
            val summaries = withContext(Dispatchers.Default) { buildImportSummary(existing, toImport, method) }

            _uiState.update {
                it.copy(duplicateLines = duplicates, excludedLines = excluded, summaries = summaries)
            }
        }
    }
}
