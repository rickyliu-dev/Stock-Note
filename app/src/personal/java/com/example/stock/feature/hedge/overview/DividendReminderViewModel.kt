package com.example.stock.feature.hedge.overview

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.dividend.repository.DividendReminderSettingsRepository
import com.example.stock.core.domain.dividend.repository.ExDividendScheduleRepository
import com.example.stock.core.domain.hedge.calc.FuturesDividendReminderCalculator
import com.example.stock.core.domain.hedge.model.FuturesDividendReminder
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import com.example.stock.core.domain.hedge.repository.FuturesPositionRepository
import com.example.stock.core.domain.hedge.repository.HedgeClock
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 期貨除息提醒的畫面狀態 */
data class DividendReminderUiState(
    val reminders: List<FuturesDividendReminder> = emptyList(),
    val error: String? = null
)

/**
 * 期貨部位的除息提醒（2026-12-15）：避險頁期貨分頁最上面。現貨的快除息、記股息改放首頁（Basic 也有）。
 * 打開時半天內沒抓過就抓一次除息預告，按「更新報價」也會抓；設定裡關掉「期貨部位除息扣款」就都不做。
 * 只在 App 裡提示，不發手機通知。
 */
@HiltViewModel
class DividendReminderViewModel @Inject constructor(
    private val scheduleRepository: ExDividendScheduleRepository,
    private val settingsRepository: DividendReminderSettingsRepository,
    positionRepository: FuturesPositionRepository,
    specRepository: FuturesContractSpecRepository,
    private val clock: HedgeClock
) : ViewModel() {

    private val error = MutableStateFlow<String?>(null)

    private val reminders = combine(
        scheduleRepository.events,
        scheduleRepository.dismissed,
        settingsRepository.settings,
        positionRepository.observeAll(),
        specRepository.observeAll()
    ) { events, dismissed, settings, positions, specs ->
        FuturesDividendReminderCalculator.reminders(
            events = events,
            positions = positions,
            specs = specs,
            settings = settings,
            dismissed = dismissed,
            today = clock.today()
        )
    }

    val uiState: StateFlow<DividendReminderUiState> = combine(reminders, error) { list, message ->
        DividendReminderUiState(reminders = list, error = message)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DividendReminderUiState())

    init {
        refresh(minAgeSeconds = AUTO_REFRESH_SECONDS)
    }

    fun refresh(minAgeSeconds: Long = 0L) {
        viewModelScope.launch {
            if (!settingsRepository.settings.first().showsFutures) return@launch
            error.value = scheduleRepository.refresh(minAgeSeconds)
        }
    }

    fun dismiss(reminder: FuturesDividendReminder) {
        viewModelScope.launch { scheduleRepository.dismiss(reminder.key) }
    }

    private companion object {
        /** 打開避險頁時，半天內抓過就不再抓 */
        const val AUTO_REFRESH_SECONDS = 12L * 60L * 60L
    }
}
