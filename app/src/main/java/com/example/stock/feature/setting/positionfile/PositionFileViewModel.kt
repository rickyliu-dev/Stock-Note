package com.example.stock.feature.setting.positionfile

import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.positionfile.PositionFileAvailability
import com.example.stock.core.domain.positionfile.PositionFileSettingsRepository
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.util.DriveAuthResult
import com.example.stock.core.util.GoogleDriveManager
import com.example.stock.core.util.PositionFileSync
import com.example.stock.core.util.PositionFileSyncResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 選哪一個帳戶的部位要寫上雲端（2026-12-28）。
 * 選帳戶時先在畫面上要 drive.file 權限，同意了才記下選擇並立刻寫一份；之後每次備份跟著更新。
 */
@HiltViewModel
class PositionFileViewModel @Inject constructor(
    availability: PositionFileAvailability,
    private val positionFileSettings: PositionFileSettingsRepository,
    private val settingsRepository: SettingsRepository,
    transactionRepository: TransactionRepository,
    private val googleDriveManager: GoogleDriveManager,
    private val positionFileSync: PositionFileSync
) : ViewModel() {

    val uiState: StateFlow<PositionFileUiState> = combine(
        positionFileSettings.settings,
        transactionRepository.allAccounts
    ) { settings, accounts ->
        val selectedAccountId = settings.accountId?.takeIf { id -> accounts.any { it.id == id } }
        PositionFileUiState(
            isAvailable = availability.enabled,
            accounts = accounts,
            selectedAccountId = selectedAccountId,
            updatedAt = settings.updatedAt,
            hasLeftoverFile = selectedAccountId == null && settings.remoteFileMayExist
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        PositionFileUiState(isAvailable = availability.enabled)
    )

    private val _isWorking = MutableStateFlow(false)
    val isWorking = _isWorking.asStateFlow()

    /** 向 Google 要部位檔的權限；已同意過會直接回傳 Granted，不會跳畫面 */
    fun requestAccess(onResult: (DriveAuthResult) -> Unit) {
        viewModelScope.launch {
            _isWorking.value = true
            val email = settingsRepository.googleDriveAccountFlow.first()?.email
            val result = if (email == null) {
                DriveAuthResult.Failed("請先登入 Google 帳號")
            } else {
                googleDriveManager.requestPositionFileAuthorization(email)
            }
            _isWorking.value = false
            onResult(result)
        }
    }

    /** 解析授權畫面回傳的 Intent */
    fun handleAuthorizationResult(data: Intent?): DriveAuthResult =
        googleDriveManager.authorizationResultFromIntent(data)

    /** 取得權限後：記下選的帳戶並立刻寫一份 */
    fun selectAccount(accountId: Long, accessToken: String, onMessage: (String) -> Unit) =
        applySelection(accountId, accessToken, onMessage)

    /** 不上傳：先關掉，再刪雲端的檔案 */
    fun turnOff(onMessage: (String) -> Unit) = applySelection(null, null, onMessage)

    private fun applySelection(accountId: Long?, accessToken: String?, onMessage: (String) -> Unit) {
        viewModelScope.launch {
            _isWorking.value = true
            positionFileSettings.selectAccount(accountId)
            val result = positionFileSync.sync(accessToken)
            _isWorking.value = false
            onMessage(PositionFileMessages.afterSelection(result))
        }
    }
}
