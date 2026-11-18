package com.example.stock.feature.hedge.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.repository.HedgeSnapshotRepository
import com.example.stock.core.domain.hedge.repository.RebalanceRecordRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import javax.inject.Inject

@HiltViewModel
class HedgeHistoryViewModel @Inject constructor(
    private val rebalanceRecordRepository: RebalanceRecordRepository,
    private val snapshotRepository: HedgeSnapshotRepository
) : ViewModel() {

    val uiState: StateFlow<HedgeHistoryUiState> = combine(
        rebalanceRecordRepository.observeAll(),
        snapshotRepository.observeAll()
    ) { rebalanceRecords, snapshots ->
        HedgeHistoryUiState(isLoading = false, rebalanceRecords = rebalanceRecords, snapshots = snapshots)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HedgeHistoryUiState())

    /** 刪除輸入錯的那一筆。刪掉最新一筆後，檢查點會改用前一筆的基礎起算 */
    fun deleteRebalanceRecord(id: Long) {
        viewModelScope.launch { rebalanceRecordRepository.delete(id) }
    }

    fun deleteSnapshot(date: LocalDate) {
        viewModelScope.launch { snapshotRepository.delete(date) }
    }
}
