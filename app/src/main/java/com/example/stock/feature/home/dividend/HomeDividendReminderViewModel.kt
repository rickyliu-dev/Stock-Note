package com.example.stock.feature.home.dividend

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.dividend.DividendReminderAvailability
import com.example.stock.core.domain.dividend.SpotDividendReminderCalculator
import com.example.stock.core.domain.dividend.model.SpotDividendReminder
import com.example.stock.core.domain.dividend.repository.DividendHoldingsSource
import com.example.stock.core.domain.dividend.repository.DividendReminderSettingsRepository
import com.example.stock.core.domain.dividend.repository.ExDividendScheduleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/** 首頁配息提醒的畫面狀態 */
data class HomeDividendReminderUiState(
    val reminders: List<SpotDividendReminder> = emptyList(),
    val error: String? = null
)

/**
 * 首頁的現貨配息提醒（2026-12-15，Basic、Pro 都有）：快除息、已除息待記股息。
 * 打開首頁時半天內沒抓過就抓一次除息預告；設定裡全部關掉就不抓。只在 App 裡提示，不發手機通知。
 */
@HiltViewModel
class HomeDividendReminderViewModel @Inject constructor(
    private val scheduleRepository: ExDividendScheduleRepository,
    private val settingsRepository: DividendReminderSettingsRepository,
    private val availability: DividendReminderAvailability,
    holdingsSource: DividendHoldingsSource,
    private val clock: Clock
) : ViewModel() {

    private val error = MutableStateFlow<String?>(null)

    private val reminders = combine(
        scheduleRepository.events,
        scheduleRepository.dismissed,
        holdingsSource.observeHoldings(),
        holdingsSource.observeDividendRecords(),
        settingsRepository.settings
    ) { events, dismissed, holdings, records, settings ->
        SpotDividendReminderCalculator.reminders(
            events = events,
            holdings = holdings,
            dividendRecords = records,
            settings = settings,
            dismissed = dismissed,
            today = clock.todayIn(TimeZone.currentSystemDefault())
        )
    }

    val uiState: StateFlow<HomeDividendReminderUiState> = combine(reminders, error) { list, message ->
        HomeDividendReminderUiState(reminders = list, error = message)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HomeDividendReminderUiState())

    init {
        viewModelScope.launch {
            if (settingsRepository.settings.first().showsAny(availability.futuresReminder)) {
                error.value = scheduleRepository.refresh(AUTO_REFRESH_SECONDS)
            }
        }
    }

    fun dismiss(reminder: SpotDividendReminder) {
        viewModelScope.launch { scheduleRepository.dismiss(reminder.key) }
    }

    private companion object {
        /** 打開首頁時，半天內抓過就不再抓 */
        const val AUTO_REFRESH_SECONDS = 12L * 60L * 60L
    }
}
