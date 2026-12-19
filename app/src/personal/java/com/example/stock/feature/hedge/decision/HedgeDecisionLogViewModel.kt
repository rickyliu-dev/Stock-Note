package com.example.stock.feature.hedge.decision

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.decision.DeleteHedgeDecisionLogUseCase
import com.example.stock.core.domain.hedge.decision.HedgeDecisionKind
import com.example.stock.core.domain.hedge.decision.HedgeDecisionLog
import com.example.stock.core.domain.hedge.decision.HedgeDecisionLogRepository
import com.example.stock.core.domain.hedge.decision.UpdateHedgeDecisionReasonUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 避險決策紀錄頁（2026-12-19）。
 *
 * @param filter null = 全部；也可以只看空單比例或出金門檻
 */
data class HedgeDecisionLogUiState(
    val isLoading: Boolean = true,
    val logs: List<HedgeDecisionLog> = emptyList(),
    val filter: HedgeDecisionKind? = null,
    val totalCount: Int = 0
)

@HiltViewModel
class HedgeDecisionLogViewModel @Inject constructor(
    repository: HedgeDecisionLogRepository,
    private val updateReason: UpdateHedgeDecisionReasonUseCase,
    private val deleteLog: DeleteHedgeDecisionLogUseCase
) : ViewModel() {

    private val filter = MutableStateFlow<HedgeDecisionKind?>(null)

    val uiState: StateFlow<HedgeDecisionLogUiState> = combine(repository.observeAll(), filter) { logs, kind ->
        HedgeDecisionLogUiState(
            isLoading = false,
            logs = if (kind == null) logs else logs.filter { it.kind == kind },
            filter = kind,
            totalCount = logs.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), HedgeDecisionLogUiState())

    fun setFilter(kind: HedgeDecisionKind?) {
        filter.value = kind
    }

    fun saveReason(id: Long, reason: String) {
        viewModelScope.launch { updateReason(id, reason) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { deleteLog(id) }
    }
}
