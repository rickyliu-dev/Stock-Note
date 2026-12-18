package com.example.stock.feature.hedge.totalasset

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.debt.DebtRepository
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import com.example.stock.core.domain.totalasset.RecordTotalAssetSnapshotUseCase
import com.example.stock.core.domain.totalasset.TotalAssetCalculator
import com.example.stock.core.domain.totalasset.TotalAssetChartCalculator
import com.example.stock.core.domain.totalasset.TotalAssetChartValue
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
import kotlinx.coroutines.flow.update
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
    debtRepository: DebtRepository,
    private val clock: HedgeClock
) : ViewModel() {

    /** 圖的選項：區間、畫資產還是淨值 */
    private data class ChartOptions(
        val range: TotalAssetRange = TotalAssetRange.MONTH,
        val value: TotalAssetChartValue = TotalAssetChartValue.ASSET
    )

    private val options = MutableStateFlow(ChartOptions())

    val uiState: StateFlow<TotalAssetUiState> = combine(
        repository.observeSnapshots(),
        repository.observeSelectedAccountIds(),
        spotHoldingsSource.observeAccounts(),
        debtRepository.observeAll(),
        options
    ) { snapshots, selected, accounts, debts, chartOptions ->
        // v26 以前存的點沒有負債：用現在的負債紀錄推回那天
        val filled = TotalAssetCalculator.fillMissingDebt(snapshots, debts)
        val points = TotalAssetChartCalculator.inRange(filled, chartOptions.range, clock.today())
        val effective = TotalAssetCalculator.effectiveAccountIds(accounts, selected)
        TotalAssetUiState(
            isLoaded = true,
            range = chartOptions.range,
            points = points,
            percents = TotalAssetChartCalculator.percentSeries(points, chartOptions.value),
            periodChange = TotalAssetChartCalculator.periodChange(points, chartOptions.value),
            latest = filled.maxByOrNull { it.date },
            accounts = TotalAssetCalculator.selectableAccounts(accounts).map {
                TotalAssetAccountRow(
                    accountId = it.id,
                    name = it.name,
                    checked = it.id in effective,
                    hasCash = it.cashManagementEnabled
                )
            },
            followsAllAccounts = selected == null,
            chartValue = chartOptions.value,
            hasDebtRecords = debts.isNotEmpty()
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TotalAssetUiState())

    init {
        recordToday()
    }

    fun selectRange(newRange: TotalAssetRange) {
        options.update { it.copy(range = newRange) }
    }

    fun selectChartValue(value: TotalAssetChartValue) {
        options.update { it.copy(value = value) }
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
