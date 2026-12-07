package com.example.stock.feature.setting

import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.data.EnterConstants
import com.example.stock.core.domain.model.MarketConstants
import com.example.stock.core.domain.model.DashboardIds
import com.example.stock.core.domain.model.AutoBackupInterval
import com.example.stock.core.domain.model.DashboardSettingItem
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.data.repository.TransactionRepository
import com.example.stock.core.util.AutoBackupScheduler
import com.example.stock.core.util.BackupInspection
import com.example.stock.core.util.CloudBackupInspection
import com.example.stock.core.util.CsvManager
import com.example.stock.core.util.DriveAuthResult
import com.example.stock.core.util.GoogleDriveManager
import com.example.stock.core.util.LocalBackupManager
import com.example.stock.core.util.PreRestoreBackup
import com.example.stock.core.util.RestoreResult
import com.example.stock.feature.detail.DashboardMetricsBuilder
import com.example.stock.feature.detail.component.DashboardMetric
import com.example.stock.navigation.SettingsEntry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val transactionRepository: TransactionRepository,
    private val googleDriveManager: GoogleDriveManager,
    private val localBackupManager: LocalBackupManager,
    private val preRestoreBackup: PreRestoreBackup,
    private val autoBackupScheduler: AutoBackupScheduler,
    private val importExcelUseCase: com.example.stock.core.domain.ImportExcelUseCase,
    settingsEntries: Set<@JvmSuppressWildcards SettingsEntry>
) : ViewModel() {
    private var saveJob: Job? = null

    // flavor 提供的設定分類；注入後不會再變，依標題排序讓顯示順序固定
    val settingsEntries: List<SettingsEntry> = settingsEntries.sortedBy { it.title }

    // 畫面的狀態
    var feeRate by mutableStateOf(MarketConstants.Taiwan.DEFAULT_FEE_RATE)
    var discount by mutableStateOf(MarketConstants.Taiwan.DISCOUNT)
    var minFee by mutableStateOf(MarketConstants.Taiwan.DEFAULT_MIN_FEE)
    var showPreDeduct by mutableStateOf(false)

    private val _dashboardSettings = MutableStateFlow<List<DashboardSettingItem>>(emptyList())
    val dashboardSettings = _dashboardSettings.asStateFlow()

    // 自訂儀表板版面的預覽：示範數字，套用目前的版面、累積／庫存模式與含息設定
    val dashboardPreview: StateFlow<List<DashboardMetric>> = combine(
        _dashboardSettings,
        repository.includeDividendsFlow,
        repository.cumulativeProfitModeFlow
    ) { layout, includeDiv, isCum ->
        DashboardMetricsBuilder.build(
            layout = layout,
            position = DashboardPreviewSample.position,
            includeDividends = includeDiv,
            isCumulative = isCum,
            holdingDays = DashboardPreviewSample.HOLDING_DAYS
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lastUpdateTimestampFlow = repository.lastUpdateTimestampFlow

    val autoBackupInterval = repository.autoBackupIntervalFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AutoBackupInterval.OFF
    )



    init {
        viewModelScope.launch {
            repository.twSettingsFlow.collect { (f, d, m, show) ->
                feeRate = f
                discount = d
                minFee = m
                showPreDeduct = show
            }
        }

        viewModelScope.launch {
            // 第一次使用時 Repository 會給預設版面，舊版面也已補齊新項目
            repository.dashboardSettingsFlow.collect { layout ->
                _dashboardSettings.value = layout
            }
        }
    }

    fun autoSaveWithDelay() {
        saveJob?.cancel()

        saveJob = viewModelScope.launch {
            delay(EnterConstants.DEBOUNCE_DELAY)
            saveSettings()
        }
    }

    fun saveSettings(onComplete: (() -> Unit)? = null) {
        saveJob?.cancel()

        viewModelScope.launch {
            repository.saveTwSettings(feeRate, discount, minFee, showPreDeduct)

            onComplete?.invoke()
        }
    }

    // 按鈕使用
    fun togglePreDeduct(checked: Boolean) {
        showPreDeduct = checked
        autoSaveWithDelay()
    }

    fun setAutoBackupInterval(interval: AutoBackupInterval) {
        viewModelScope.launch {
            repository.setAutoBackupInterval(interval)
            autoBackupScheduler.schedule(interval)
        }
    }


    // 切換顯示/隱藏
    fun toggleDashboardItemVisibility(id: DashboardIds) {
        val currentList = _dashboardSettings.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == id }

        if (index != -1) {
            val item = currentList[index]
            currentList[index] = item.copy(isVisible = !item.isVisible)
            _dashboardSettings.value = currentList

            viewModelScope.launch {
                repository.saveDashboardSettings(_dashboardSettings.value)
            }
        }
    }

    fun swapDashboardItems(fromIndex: Int, toIndex: Int) {
        val currentList = _dashboardSettings.value.toMutableList()
        if (fromIndex in currentList.indices && toIndex in currentList.indices) {
            val movedItem = currentList.removeAt(fromIndex)
            currentList.add(toIndex, movedItem)
            _dashboardSettings.value = currentList

            viewModelScope.launch {
                repository.saveDashboardSettings(_dashboardSettings.value)
            }
        }
    }

    private val _isBackupLoading = MutableStateFlow(false)
    val isBackupLoading = _isBackupLoading.asStateFlow()

    /** 已授權雲端備份的 Google 帳號；null 代表未登入 */
    val googleDriveAccount = repository.googleDriveAccountFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    /** 向 Google 要求 Drive 授權；已登入時指定該帳號，避免每次都跳帳號選擇 */
    fun requestDriveAccess(onResult: (DriveAuthResult) -> Unit) {
        viewModelScope.launch {
            val email = repository.googleDriveAccountFlow.first()?.email
            onResult(googleDriveManager.requestAuthorization(email))
        }
    }

    /** 解析授權畫面回傳的 Intent */
    fun handleAuthorizationResult(data: Intent?): DriveAuthResult =
        googleDriveManager.authorizationResultFromIntent(data)

    /**
     * 取得授權後：記下帳號，再執行對應操作。
     * onResult(是否成功, 可顯示給使用者的訊息)
     */
    fun runDriveAction(action: GoogleDriveAction, accessToken: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            _isBackupLoading.value = true
            val account = try {
                googleDriveManager.fetchAccount(accessToken)
            } catch (e: Exception) {
                android.util.Log.e("SettingsViewModel", "取得 Google 帳號資訊失敗", e)
                null
            }
            if (account == null) {
                _isBackupLoading.value = false
                onResult(false, "無法取得 Google 帳號資訊，請稍後再試")
                return@launch
            }
            repository.setGoogleDriveAccount(account)

            when (action) {
                GoogleDriveAction.LOGIN -> {
                    _isBackupLoading.value = false
                    onResult(true, "登入成功！")
                }
                GoogleDriveAction.BACKUP -> {
                    val success = googleDriveManager.backupDatabase(accessToken)
                    if (success) {
                        repository.setLastUpdateTimestamp(System.currentTimeMillis())
                    }
                    _isBackupLoading.value = false
                    onResult(success, if (success) "備份成功！" else "備份失敗")
                }
                GoogleDriveAction.RESTORE -> {
                    // 先查雲端備份時間，不覆蓋；通過就等使用者在確認框按「還原」（雜項 22）
                    val inspection = googleDriveManager.inspectCloudBackup(accessToken)
                    _isBackupLoading.value = false
                    when (inspection) {
                        is CloudBackupInspection.Ready ->
                            _pendingCloudRestore.value = PendingCloudRestore(accessToken, account.email, inspection.files)
                        is CloudBackupInspection.Rejected -> onResult(false, inspection.result.userMessage)
                    }
                }
            }
        }
    }

    // 查過雲端、等待使用者確認的雲端還原（雜項 22）
    private val _pendingCloudRestore = MutableStateFlow<PendingCloudRestore?>(null)
    val pendingCloudRestore = _pendingCloudRestore.asStateFlow()

    /** 確認框按「還原」：下載並覆蓋；onResult(是否成功, 可顯示給使用者的訊息)，成功時 App 會重啟 */
    fun confirmCloudRestore(onResult: (Boolean, String) -> Unit) {
        val pending = _pendingCloudRestore.value ?: return
        _pendingCloudRestore.value = null
        viewModelScope.launch {
            _isBackupLoading.value = true
            // 先自動保存目前的資料，保存失敗就不還原（雜項 22 第二階段）
            if (!preRestoreBackup.save()) {
                _isBackupLoading.value = false
                onResult(false, PRE_RESTORE_SAVE_FAILED)
                return@launch
            }
            val result = googleDriveManager.restoreDatabase(pending.accessToken)
            val success = result is RestoreResult.Success
            _isBackupLoading.value = false
            if (success) {
                android.util.Log.d("SettingsViewModel", "資料庫還原成功，UI 應已自動更新")
            }
            onResult(success, result.userMessage)
        }
    }

    /** 確認框按「取消」：什麼都不做 */
    fun cancelCloudRestore() {
        _pendingCloudRestore.value = null
    }

    /** 登出：清除記錄的帳號，之後自動備份會略過，直到再次登入 */
    fun signOutFromGoogle(onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            repository.setGoogleDriveAccount(null)
            android.util.Log.d("SettingsViewModel", "Google 帳號已登出")
            onResult(true)
        }
    }

    // --- 本地備份（存成 zip 到自選位置，不需登入） ---
    private val _isLocalBackupLoading = MutableStateFlow(false)
    val isLocalBackupLoading = _isLocalBackupLoading.asStateFlow()

    fun backupToFile(uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            _isLocalBackupLoading.value = true
            val success = localBackupManager.backupTo(uri)
            _isLocalBackupLoading.value = false
            onResult(success)
        }
    }

    // 還原前自動保存的時間；null ＝ 沒有可復原的資料，設定頁不顯示「復原上次還原」
    private val _preRestoreSavedAt = MutableStateFlow<Instant?>(null)
    val preRestoreSavedAt = _preRestoreSavedAt.asStateFlow()

    init {
        // 要放在 _preRestoreSavedAt 宣告之後；還原成功會重啟 App，ViewModel 重建時再讀一次就是最新狀態
        viewModelScope.launch { _preRestoreSavedAt.value = preRestoreBackup.savedAt() }
    }

    // 檢查通過、等待使用者確認的本地還原（雜項 22）
    private val _pendingLocalRestore = MutableStateFlow<PendingLocalRestore?>(null)
    val pendingLocalRestore = _pendingLocalRestore.asStateFlow()

    /** 選好備份檔後先檢查，不覆蓋；通過就等使用者確認，沒通過時 onRejected(可顯示給使用者的訊息) */
    fun inspectRestoreFile(uri: Uri, onRejected: (String) -> Unit) {
        viewModelScope.launch {
            _isLocalBackupLoading.value = true
            val inspection = localBackupManager.inspect(uri)
            _isLocalBackupLoading.value = false
            when (inspection) {
                is BackupInspection.Ready -> _pendingLocalRestore.value = PendingLocalRestore(uri, inspection.info)
                is BackupInspection.Rejected -> onRejected(inspection.result.userMessage)
            }
        }
    }

    /** 「復原上次還原」：檢查還原前自動保存的那份，通過就等使用者確認（雜項 22 第二階段） */
    fun inspectUndoRestore(onRejected: (String) -> Unit) {
        viewModelScope.launch {
            _isLocalBackupLoading.value = true
            val uri = preRestoreBackup.uri()
            val inspection = localBackupManager.inspect(uri)
            _isLocalBackupLoading.value = false
            when (inspection) {
                is BackupInspection.Ready ->
                    _pendingLocalRestore.value = PendingLocalRestore(uri, inspection.info, isUndo = true)
                is BackupInspection.Rejected -> onRejected(inspection.result.userMessage)
            }
        }
    }

    /**
     * 確認框按「還原」。一般還原先自動保存目前的資料，保存失敗就不還原；
     * 復原不再保存（會蓋掉正要復原的那份），成功後刪掉那份。
     */
    fun confirmLocalRestore(onResult: (Boolean, String) -> Unit) {
        val pending = _pendingLocalRestore.value ?: return
        _pendingLocalRestore.value = null
        viewModelScope.launch {
            _isLocalBackupLoading.value = true
            val result = if (pending.isUndo) {
                localBackupManager.restoreFrom(pending.uri, afterSuccess = preRestoreBackup::delete)
            } else if (preRestoreBackup.save()) {
                localBackupManager.restoreFrom(pending.uri)
            } else {
                null
            }
            _isLocalBackupLoading.value = false
            if (result == null) {
                onResult(false, PRE_RESTORE_SAVE_FAILED)
            } else {
                onResult(result is RestoreResult.Success, result.userMessage)
            }
        }
    }

    /** 確認框按「取消」：什麼都不做 */
    fun cancelLocalRestore() {
        _pendingLocalRestore.value = null
    }

    fun importExcel(context: android.content.Context, uri: Uri, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val importedItems = context.contentResolver.openInputStream(uri)?.let { importExcelUseCase.execute(it) } ?: emptyList()
                if (importedItems.isNotEmpty()) {
                    transactionRepository.upsertTransactions(importedItems)
                    withContext(Dispatchers.Main) {
                        onResult(true, "成功匯入 ${importedItems.size} 筆 Excel 資料")
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        onResult(false, "找不到有效的 Excel 資料內容")
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onResult(false, "Excel 匯入出錯：${e.localizedMessage}")
                }
            }
        }
    }


    // --- 新增：CSV 匯入暫存狀態 ---
    var csvHeader by mutableStateOf<List<String>?>(null)
    var pendingCsvUri by mutableStateOf<Uri?>(null)

    fun prepareCsvImport(uri: Uri, context: android.content.Context) {
        viewModelScope.launch(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                val header = CsvManager.readHeader(inputStream)
                if (header != null) {
                    withContext(Dispatchers.Main) {
                        csvHeader = header
                        pendingCsvUri = uri
                    }
                } else {
                    // 處理讀取標頭失敗
                }
            }
        }
    }

    fun clearCsvImport() {
        csvHeader = null
        pendingCsvUri = null
    }

    fun executeCsvImport(
        context: android.content.Context,
        mapping: Map<String, Int>,
        customValues: Map<String, String>,
        onResult: (Boolean, String) -> Unit
    ) {
        val uri = pendingCsvUri ?: return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                context.contentResolver.openInputStream(uri)?.use { inputStream ->
                    val importedItems = CsvManager.parseCsv(inputStream, mapping, customValues)
                    if (importedItems.isNotEmpty()) {
                        transactionRepository.upsertTransactions(importedItems)
                        withContext(Dispatchers.Main) {
                            onResult(true, "成功匯入 ${importedItems.size} 筆資料")
                            clearCsvImport()
                        }
                    } else {
                        withContext(Dispatchers.Main) {
                            onResult(false, "找不到有效的資料內容，請檢查對應欄位是否正確")
                        }
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onResult(false, "匯入出錯：${e.localizedMessage}")
                }
            }
        }
    }

    suspend fun getAllTransactionsForExport(): List<TransactionItem> {
        return transactionRepository.transactionsDesc.first()
    }

    private companion object {
        const val PRE_RESTORE_SAVE_FAILED = "無法自動保存目前的資料，已取消還原"
    }
}
