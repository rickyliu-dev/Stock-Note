package com.example.stock.feature.hedge.alert

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.alert.CheckMaintenanceAlertsUseCase
import com.example.stock.core.domain.alert.MaintenanceAlertNotifier
import com.example.stock.core.domain.alert.MaintenanceAlertPreferences
import com.example.stock.core.domain.alert.MaintenanceAlertScheduler
import com.example.stock.core.domain.alert.MaintenanceAlertSettings
import com.example.stock.core.domain.debt.DebtCalculator
import com.example.stock.core.domain.debt.DebtRepository
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.debt.PledgeAlertPreferences
import com.example.stock.core.domain.debt.PledgeAlertThresholds
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeOverviewUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import java.math.BigDecimal
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 維持率通知頁（2026-12-19）。
 * @param lowPct 期貨的下限線 = 規則參數的維持率下限
 * @param highPct 期貨的上限線 = 出金門檻
 * @param estimatedRatio 現在的估算維持率；估算不出來時 null
 * @param pledgeThresholds 質押的兩條提醒線（資產頁「負債」右上角齒輪改）
 * @param pledges 有填股票和股數的質押：名稱、代號、現在的維持率（沒有報價時 null）
 * @param message 「現在檢查一次」「送測試通知」的結果
 */
data class MaintenanceAlertUiState(
    val isLoaded: Boolean = false,
    val settings: MaintenanceAlertSettings = MaintenanceAlertSettings(),
    val lowPct: Long = 0L,
    val highPct: Long = 0L,
    val estimatedRatio: BigDecimal? = null,
    val pledgeThresholds: PledgeAlertThresholds = PledgeAlertThresholds.DEFAULT,
    val pledges: List<PledgeRatioRow> = emptyList(),
    val message: String? = null
)

data class PledgeRatioRow(val name: String, val symbol: String, val ratioPct: Double?)

@HiltViewModel
class MaintenanceAlertViewModel @Inject constructor(
    private val preferences: MaintenanceAlertPreferences,
    private val scheduler: MaintenanceAlertScheduler,
    private val checkAlerts: CheckMaintenanceAlertsUseCase,
    private val notifier: MaintenanceAlertNotifier,
    observeHedgeOverview: ObserveHedgeOverviewUseCase,
    debtRepository: DebtRepository,
    spotHoldingsSource: SpotHoldingsSource,
    pledgeAlertPreferences: PledgeAlertPreferences
) : ViewModel() {

    private val message = MutableStateFlow<String?>(null)

    private val pledgeRows = combine(debtRepository.observeAll(), spotHoldingsSource.observeQuotePrices()) { debts, quotes ->
        debts.filter { it.type == DebtType.PLEDGE && it.pledgedSymbol != null }.map { record ->
            val symbol = record.pledgedSymbol.orEmpty()
            PledgeRatioRow(
                name = record.name,
                symbol = symbol,
                ratioPct = DebtCalculator.pledgeMaintenancePercent(record, quotes[symbol]?.toDouble())
            )
        }
    }

    val uiState: StateFlow<MaintenanceAlertUiState> = combine(
        preferences.settingsFlow,
        observeHedgeOverview(),
        pledgeRows,
        pledgeAlertPreferences.thresholdsFlow,
        message
    ) { settings, overview, pledges, thresholds, msg ->
        MaintenanceAlertUiState(
            isLoaded = true,
            settings = settings,
            lowPct = overview.rules.maintenanceFloorPct,
            highPct = overview.rules.withdrawTriggerPct,
            estimatedRatio = overview.maintenanceEstimate?.maintenance?.ratioPct,
            pledgeThresholds = thresholds,
            pledges = pledges,
            message = msg
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MaintenanceAlertUiState())

    /** 打開時馬上用目前的報價檢查一次：已經在線外就會先收到一則 */
    fun setHedgeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setHedgeEnabled(enabled)
            applyAndCheck(enabled)
        }
    }

    fun setPledgeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setPledgeEnabled(enabled)
            applyAndCheck(enabled)
        }
    }

    private suspend fun applyAndCheck(enabled: Boolean) {
        scheduler.apply(preferences.settingsFlow.first())
        if (enabled) checkAlerts()
        message.value = null
    }

    fun checkNow() {
        viewModelScope.launch {
            val alerts = checkAlerts()
            message.value = if (alerts.isEmpty()) {
                "檢查完了：沒有新跨線的（已經通知過、還沒回到線內的不會再通知）。"
            } else {
                "推了 ${alerts.size} 則通知。"
            }
        }
    }

    fun sendTest() {
        message.value = if (notifier.notifyTest()) {
            "已送出測試通知。"
        } else {
            "沒有通知權限：到手機設定 → 應用程式 → Stock Pro → 通知 打開。"
        }
    }

    fun showMessage(text: String) {
        message.value = text
    }
}
