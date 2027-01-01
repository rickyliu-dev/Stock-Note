package com.example.stock.feature.home.asset

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.asset.AssetHistoryStaleRepository
import com.example.stock.core.domain.repository.AssetHistoryRepository
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.util.AssetBackfillScheduler
import com.example.stock.core.util.AssetBackfillState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/**
 * 首頁的資產走勢重算提醒（2026-12-18 使用者決定）：
 * 交易改動後不自動重算，這裡提醒「走勢還沒反映 X 之後的改動」，使用者按「重算」才清掉那天以後（今天以前）的點，
 * 再用帳戶管理同一個「立即補回」工作把缺的日子補回。
 */
@HiltViewModel
class AssetRecomputeReminderViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val assetHistoryRepository: AssetHistoryRepository,
    private val staleRepository: AssetHistoryStaleRepository,
    private val backfillScheduler: AssetBackfillScheduler,
    private val clock: Clock
) : ViewModel() {

    /** 按過「重算」的帳戶；補回結束前顯示進度 */
    private val recomputingAccountId = MutableStateFlow<Long?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<AssetRecomputeUiState> = settingsRepository.currentAccountIdFlow
        .flatMapLatest { accountId ->
            combine(
                staleRepository.staleFrom(accountId),
                assetHistoryRepository.snapshots(accountId),
                backfillScheduler.fullBackfillState,
                recomputingAccountId
            ) { staleFrom, snapshots, backfill, recomputing ->
                val today = today()
                // 只有今天以前、過期日期以後有點時才提醒；今天的點首頁會用即時報價重寫
                val visibleStaleFrom = staleFrom?.takeIf { from ->
                    snapshots.any { it.date >= from.toString() && it.date < today.toString() }
                }
                AssetRecomputeUiState(
                    accountId = accountId,
                    staleFrom = visibleStaleFrom,
                    backfill = if (recomputing == accountId) backfill else AssetBackfillState.Idle
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AssetRecomputeUiState())

    fun recompute() {
        viewModelScope.launch {
            val accountId = settingsRepository.currentAccountIdFlow.first()
            val from = staleRepository.staleFrom(accountId).first() ?: return@launch
            val today = today()
            // 清點、取消提醒、排補回要一起做完：中途離開畫面只做一半的話，提醒會再跑出來
            withContext(NonCancellable) {
                assetHistoryRepository.clearRange(accountId, from, before = today)
                staleRepository.onRecompute(accountId, clearedFrom = from, today = today)
                recomputingAccountId.value = accountId
                backfillScheduler.startFullBackfill(accountId)
            }
        }
    }

    fun dismissResult() {
        recomputingAccountId.value = null
    }

    private fun today(): LocalDate = clock.todayIn(TimeZone.currentSystemDefault())
}

data class AssetRecomputeUiState(
    val accountId: Long = 0L,
    /** 走勢從這天起過期；null 代表不用提醒 */
    val staleFrom: LocalDate? = null,
    /** 按過「重算」後的補回進度；沒按過是 Idle */
    val backfill: AssetBackfillState = AssetBackfillState.Idle
)
