package com.example.stock.feature.hedge.totalasset

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import com.example.stock.core.domain.totalasset.RecordTotalAssetSnapshotUseCase
import com.example.stock.core.domain.totalasset.TotalAssetCalculator
import com.example.stock.core.domain.totalasset.TotalAssetChartCalculator
import com.example.stock.core.domain.totalasset.TotalAssetRange
import com.example.stock.core.domain.totalasset.TotalAssetRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 整體資產頁（2026-12-18）：期貨權益數＋現金＋選的帳戶股票現值，看區間漲跌 %。
 * 打開時先存今天一筆（同一天覆蓋）；改帳戶選擇後也重存今天，之前的日子不動。
 */
@HiltViewModel
class TotalAssetViewModel @Inject constructor(
    private val repository: TotalAssetRepository,
    private val spotHoldingsSource: SpotHoldingsSource,
    private val recordSnapshot: RecordTotalAssetSnapshotUseCase,
    private val clock: HedgeClock
) : ViewModel() {

    private val range = MutableStateFlow(TotalAssetRange.MONTH)

    val uiState: StateFlow<TotalAssetUiState> = combine(
        repository.observeSnapshots(),
        repository.observeSelectedAccountIds(),
        spotHoldingsSource.observeAccounts(),
        range
    ) { snapshots, selected, accounts, selectedRange ->
        val points = TotalAssetChartCalculator.inRange(snapshots, selectedRange, clock.today())
        val effective = TotalAssetCalculator.effectiveAccountIds(accounts, selected)
        TotalAssetUiState(
            isLoaded = true,
            range = selectedRange,
            points = points,
            percents = TotalAssetChartCalculator.percentSeries(points),
            periodChange = TotalAssetChartCalculator.periodChange(points),
            latest = snapshots.maxByOrNull { it.date },
            accounts = TotalAssetCalculator.selectableAccounts(accounts).map {
                TotalAssetAccountRow(
                    accountId = it.id,
                    name = it.name,
                    checked = it.id in effective,
                    hasCash = it.cashManagementEnabled
                )
            },
            followsAllAccounts = selected == null
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TotalAssetUiState())

    init {
        recordToday()
    }

    fun selectRange(newRange: TotalAssetRange) {
        range.value = newRange
    }

    /** 勾／取消一個帳戶；第一次改的時候，把「全部」換成明確的清單 */
    fun setAccountChecked(accountId: Long, checked: Boolean) {
        viewModelScope.launch {
            val accounts = spotHoldingsSource.observeAccounts().first()
            val current = TotalAssetCalculator.effectiveAccountIds(accounts, repository.observeSelectedAccountIds().first())
            val next = if (checked) current + accountId else current - accountId
            repository.setSelectedAccountIds(next)
            recordTodayNow()
        }
    }

    /** 回到預設：全部新台幣帳戶（之後新增的帳戶也自動算） */
    fun followAllAccounts() {
        viewModelScope.launch {
            repository.setSelectedAccountIds(null)
            recordTodayNow()
        }
    }

    private fun recordToday() {
        viewModelScope.launch { recordTodayNow() }
    }

    private suspend fun recordTodayNow() {
        try {
            recordSnapshot()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("TotalAssetViewModel", "存整體資產失敗", e)
        }
    }
}
