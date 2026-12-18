package com.example.stock.feature.setting

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.model.Account
import com.example.stock.core.domain.repository.AssetHistoryRepository
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.repository.TransactionRepository
import com.example.stock.core.domain.DeleteAccountUseCase
import com.example.stock.core.domain.asset.MissingSnapshotDates
import com.example.stock.core.domain.asset.AssetHistoryStaleRepository
import com.example.stock.core.util.AssetBackfillScheduler
import com.example.stock.core.util.AssetBackfillState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountManagementViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val settingsRepository: SettingsRepository,
    private val deleteAccountUseCase: DeleteAccountUseCase,
    private val assetHistoryRepository: AssetHistoryRepository,
    private val assetBackfillScheduler: AssetBackfillScheduler,
    private val clock: Clock,
    private val assetHistoryStaleRepository: AssetHistoryStaleRepository
) : ViewModel() {

    /** 清除走勢後立即補回的進度（卡 A3） */
    val backfillState: StateFlow<AssetBackfillState> = assetBackfillScheduler.fullBackfillState
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AssetBackfillState.Idle)

    /** 清除完成後詢問要不要立即補回；null 代表不問 */
    private val _backfillPrompt = MutableStateFlow<AssetBackfillPrompt?>(null)
    val backfillPrompt: StateFlow<AssetBackfillPrompt?> = _backfillPrompt.asStateFlow()

    val accounts: StateFlow<List<Account>> = transactionRepository.allAccounts
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val currentAccountId: StateFlow<Long> = settingsRepository.currentAccountIdFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 1L
        )

    fun addAccount(name: String, currency: String, initialBalance: Double, isCashManagementEnabled: Boolean) {
        viewModelScope.launch {
            transactionRepository.upsertAccount(
                Account(
                    name = name,
                    currency = currency,
                    initialBalance = initialBalance,
                    isCashManagementEnabled = isCashManagementEnabled
                )
            )
        }
    }

    fun updateAccount(account: Account) {
        viewModelScope.launch {
            transactionRepository.upsertAccount(account)
        }
    }

    fun deleteAccount(account: Account) {
        viewModelScope.launch {
            // 經由 UseCase 刪除：核心刪除成功後會通知各 flavor 清掉自己資料庫裡這個帳戶的資料
            deleteAccountUseCase(account.id)

            // 如果刪除的是當前選取的帳戶，則切換到剩餘的第一個帳戶
            val currentId = settingsRepository.currentAccountIdFlow.first()
            if (account.id == currentId) {
                val remaining = transactionRepository.allAccounts.first()
                if (remaining.isNotEmpty()) {
                    settingsRepository.setCurrentAccountId(remaining.first().id)
                } else {
                    // 如果沒有帳戶了，由 Repository 初始化邏輯建立或在此建立
                    // 這裡先設回 1L，Repository.init 通常會確保 1L 存在
                    settingsRepository.setCurrentAccountId(1L)
                }
            }
        }
    }

    /** 清除這個帳戶的全部資產走勢紀錄（雜項 12）；交易紀錄不受影響 */
    fun clearAssetHistory(account: Account) {
        viewModelScope.launch {
            assetHistoryRepository.clear(account.id)
            // 整個清掉之後就沒有過期的點了，首頁的重算提醒一起取消
            assetHistoryStaleRepository.clearStale(account.id)
            _backfillPrompt.value = estimateBackfill(account)
        }
    }

    /** 立即用歷史收盤補回（不設上限，WorkManager 執行，離開畫面也會繼續） */
    fun startBackfill(account: Account) {
        _backfillPrompt.value = null
        assetBackfillScheduler.startFullBackfill(account.id)
    }

    fun dismissBackfillPrompt() {
        _backfillPrompt.value = null
    }

    fun cancelBackfill() {
        assetBackfillScheduler.cancelFullBackfill()
    }

    /** 沒有交易的帳戶不需要補，回傳 null */
    private suspend fun estimateBackfill(account: Account): AssetBackfillPrompt? {
        val first = transactionRepository.transactionsByAccount(account.id).first().minOfOrNull { it.date } ?: return null
        val today = clock.todayIn(TimeZone.currentSystemDefault())
        if (first > today) return null
        val days = (first.year..today.year).flatMap { MissingSnapshotDates.weekdays(it) }.filter { it in first..today }
        val marketDays = days.count { it >= MissingSnapshotDates.FIRST_MARKET_DATE }
        return AssetBackfillPrompt(
            account = account,
            days = days.size,
            megabytes = maxOf(1, (marketDays + 9) / 10)
        )
    }

    fun selectAccount(accountId: Long) {
        viewModelScope.launch {
            settingsRepository.setCurrentAccountId(accountId)
        }
    }
}
