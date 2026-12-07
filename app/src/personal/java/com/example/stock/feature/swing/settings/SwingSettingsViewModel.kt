package com.example.stock.feature.swing.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.swing.calc.SwingAllocationCalculator
import com.example.stock.core.domain.swing.model.SwingAllocationBucket
import com.example.stock.core.domain.swing.model.SwingSettings
import com.example.stock.core.domain.swing.usecase.ObserveSwingSettingsUseCase
import com.example.stock.core.domain.swing.usecase.UpdateSwingAllocationBucketsUseCase
import com.example.stock.core.domain.swing.usecase.UpdateSwingSettingsUseCase
import com.example.stock.feature.swing.common.SwingInputParser
import com.example.stock.feature.swing.common.launchSwingInput
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 季結算設定頁（卡 41）：讀一次目前的設定當表單初值，離開時才一起寫入（雜項 15） */
@HiltViewModel
class SwingSettingsViewModel @Inject constructor(
    private val observeSettings: ObserveSwingSettingsUseCase,
    private val updateSettings: UpdateSwingSettingsUseCase,
    private val updateBuckets: UpdateSwingAllocationBucketsUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(SwingSettingsUiState())
    val uiState: StateFlow<SwingSettingsUiState> = _uiState.asStateFlow()
    private var nextKey = 0L

    init {
        viewModelScope.launch {
            val data = observeSettings().first()
            _uiState.value = SwingSettingsUiState(
                isLoading = false,
                accounts = data.accounts,
                accountId = data.settings.swingAccountId,
                profitSharePercent = SwingInputParser.bpToPercentText(data.settings.profitShareBp),
                cashCapPercent = SwingInputParser.bpToPercentText(data.settings.cashCapBp),
                buckets = data.buckets.map { SwingBucketForm(nextKey++, it.name, SwingInputParser.bpToPercentText(it.ratioBp)) }
            )
        }
    }

    fun selectAccount(accountId: Long?) = _uiState.update { it.copy(accountId = accountId, error = null) }

    fun setProfitShare(text: String) = _uiState.update { it.copy(profitSharePercent = text, error = null) }

    fun setCashCap(text: String) = _uiState.update { it.copy(cashCapPercent = text, error = null) }

    fun updateBucket(key: Long, transform: (SwingBucketForm) -> SwingBucketForm) = _uiState.update { state ->
        state.copy(buckets = state.buckets.map { if (it.key == key) transform(it) else it }, error = null)
    }

    fun addBucket() = _uiState.update { it.copy(buckets = it.buckets + SwingBucketForm(nextKey++, "", ""), error = null) }

    fun removeBucket(key: Long) = _uiState.update { state ->
        state.copy(buckets = state.buckets.filter { it.key != key }, error = null)
    }

    /** onResult(不合法的原因；null ＝ 已儲存) */
    fun save(onResult: (String?) -> Unit = {}) {
        val state = _uiState.value
        if (state.isSaving || state.isLoading) {
            // 還在載入時沒有東西可存，直接當成功（離開）
            if (state.isLoading) onResult(null)
            return
        }
        _uiState.update { it.copy(isSaving = true, error = null) }
        launchSwingInput(onResult = { error ->
            _uiState.update { it.copy(isSaving = false, error = error, saved = error == null) }
            onResult(error)
        }) {
            val settings = SwingSettings(
                swingAccountId = state.accountId,
                profitShareBp = SwingInputParser.percentToBp(state.profitSharePercent, "分紅比例"),
                cashCapBp = SwingInputParser.percentToBp(state.cashCapPercent, "現金提領上限")
            )
            val buckets = state.buckets.mapIndexed { index, form ->
                SwingAllocationBucket(
                    name = form.name,
                    ratioBp = SwingInputParser.percentToBp(form.percent, "「${form.name.ifBlank { "未命名" }}」的比例"),
                    sortOrder = index
                )
            }
            // 先檢查分配項目再寫：分配項目不合法時設定也不存（設定本身由 UpdateSwingSettingsUseCase 檢查）
            SwingAllocationCalculator.validateBuckets(buckets)
            updateSettings(settings)
            updateBuckets(buckets)
        }
    }
}
