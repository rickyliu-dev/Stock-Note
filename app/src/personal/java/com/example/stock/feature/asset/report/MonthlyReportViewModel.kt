package com.example.stock.feature.asset.report

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.data.report.MonthlyReportScheduler
import com.example.stock.core.domain.totalasset.RecordTotalAssetSnapshotUseCase
import com.example.stock.core.domain.totalasset.report.MonthlyAssetReport
import com.example.stock.core.domain.totalasset.report.MonthlyReportLinks
import com.example.stock.core.domain.totalasset.report.MonthlyReportNotifier
import com.example.stock.core.domain.totalasset.report.MonthlyReportPreferences
import com.example.stock.core.domain.totalasset.report.ObserveMonthlyAssetReportsUseCase
import com.example.stock.core.domain.totalasset.report.ReportMonth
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
 * 每月資產月報頁（2026-12-19）。
 *
 * @param reports 新的月份在前；這個月還沒過完的也在（isComplete = false）
 * @param highlightMonth 從通知點進來時是那個月，畫面捲到那張卡
 * @param notifyEnabled 每月 1 號以後推上個月月報；預設開
 * @param canNotify 有通知權限、通知沒被關掉
 */
data class MonthlyReportUiState(
    val isLoaded: Boolean = false,
    val reports: List<MonthlyAssetReport> = emptyList(),
    val highlightMonth: ReportMonth? = null,
    val notifyEnabled: Boolean = true,
    val canNotify: Boolean = true
)

@HiltViewModel
class MonthlyReportViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    observeReports: ObserveMonthlyAssetReportsUseCase,
    private val preferences: MonthlyReportPreferences,
    private val notifier: MonthlyReportNotifier,
    private val scheduler: MonthlyReportScheduler,
    private val recordSnapshot: RecordTotalAssetSnapshotUseCase
) : ViewModel() {

    private val highlight = ReportMonth.parse(savedStateHandle.get<String>(MonthlyReportLinks.ARG_MONTH))
    private val canNotify = MutableStateFlow(notifier.canNotify())

    val uiState: StateFlow<MonthlyReportUiState> = combine(
        observeReports(),
        preferences.enabledFlow,
        canNotify
    ) { reports, enabled, allowed ->
        MonthlyReportUiState(
            isLoaded = true,
            reports = reports,
            highlightMonth = highlight,
            notifyEnabled = enabled,
            canNotify = allowed
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MonthlyReportUiState(highlightMonth = highlight))

    init {
        viewModelScope.launch {
            // 這個月的月報要算到今天：先存今天一筆整體資產（同一天覆蓋），和整體資產頁一樣
            try {
                recordSnapshot()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "存整體資產失敗", e)
            }
            if (preferences.enabledFlow.first()) scheduler.ensureScheduled()
        }
    }

    /** 回到畫面、或權限對話框結束後重讀一次 */
    fun refreshPermission() {
        canNotify.value = notifier.canNotify()
    }

    fun setNotifyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferences.setEnabled(enabled)
            if (enabled) scheduler.ensureScheduled() else scheduler.cancel()
        }
    }

    /** 用最近一份月報送一則測試通知，看通知長什麼樣子、點了會不會打開這頁 */
    fun sendTest(): Boolean {
        val report = uiState.value.reports.firstOrNull { it.isComplete } ?: uiState.value.reports.firstOrNull() ?: return false
        if (!notifier.canNotify()) return false
        notifier.notify(report)
        return true
    }

    private companion object {
        const val TAG = "MonthlyReportViewModel"
    }
}
