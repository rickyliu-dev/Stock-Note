package com.example.stock.feature.setting.display

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 顯示設定子頁：每個開關切換即存（DataStore），沒有儲存按鈕 */
@HiltViewModel
class DisplaySettingsViewModel @Inject constructor(
    private val repository: SettingsRepository
) : ViewModel() {

    val showLastUpdateTime: StateFlow<Boolean> = repository.showLastUpdateTimeFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val showQuoteLabel: StateFlow<Boolean> = repository.showQuoteLabelFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    val compactTransactionCard: StateFlow<Boolean> = repository.compactTransactionCardFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val showLotProfit: StateFlow<Boolean> = repository.showLotProfitFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = true
    )

    fun setShowLotProfit(show: Boolean) {
        viewModelScope.launch { repository.setShowLotProfit(show) }
    }

    fun setShowLastUpdateTime(show: Boolean) {
        viewModelScope.launch { repository.setShowLastUpdateTime(show) }
    }

    fun setShowQuoteLabel(show: Boolean) {
        viewModelScope.launch { repository.setShowQuoteLabel(show) }
    }

    fun setCompactTransactionCard(compact: Boolean) {
        viewModelScope.launch { repository.setCompactTransactionCard(compact) }
    }
}
