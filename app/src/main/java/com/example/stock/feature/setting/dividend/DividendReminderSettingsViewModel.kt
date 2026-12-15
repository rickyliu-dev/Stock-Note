package com.example.stock.feature.setting.dividend

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.dividend.DividendReminderAvailability
import com.example.stock.core.domain.dividend.model.DividendReminderSettings
import com.example.stock.core.domain.dividend.repository.DividendReminderSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 配息提醒設定頁的畫面狀態 */
data class DividendReminderSettingsUiState(
    val settings: DividendReminderSettings = DividendReminderSettings(),
    /** Pro 才有「期貨部位除息扣款」這個選項 */
    val showFuturesOption: Boolean = false
)

/** 配息提醒設定（2026-12-15）：每個開關切換即存，沒有儲存按鈕 */
@HiltViewModel
class DividendReminderSettingsViewModel @Inject constructor(
    private val repository: DividendReminderSettingsRepository,
    availability: DividendReminderAvailability
) : ViewModel() {

    private val showFuturesOption = availability.futuresReminder

    val uiState: StateFlow<DividendReminderSettingsUiState> = repository.settings
        .map { DividendReminderSettingsUiState(settings = it, showFuturesOption = showFuturesOption) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            DividendReminderSettingsUiState(showFuturesOption = showFuturesOption)
        )

    fun setEnabled(enabled: Boolean) = update { it.copy(enabled = enabled) }

    fun setUpcoming(show: Boolean) = update { it.copy(upcoming = show) }

    fun setRecord(show: Boolean) = update { it.copy(record = show) }

    fun setFutures(show: Boolean) = update { it.copy(futures = show) }

    private fun update(change: (DividendReminderSettings) -> DividendReminderSettings) {
        viewModelScope.launch { repository.update(change(uiState.value.settings)) }
    }
}
