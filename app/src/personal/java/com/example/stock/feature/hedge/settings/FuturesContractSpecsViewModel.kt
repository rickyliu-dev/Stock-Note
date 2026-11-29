package com.example.stock.feature.hedge.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import com.example.stock.core.domain.hedge.usecase.DeleteFuturesContractSpecUseCase
import com.example.stock.core.domain.hedge.usecase.UpdateFuturesContractSpecUseCase
import com.example.stock.feature.hedge.common.HedgeInputParser
import com.example.stock.feature.hedge.common.launchHedgeInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class FuturesContractSpecsViewModel @Inject constructor(
    specRepository: FuturesContractSpecRepository,
    private val updateFuturesContractSpec: UpdateFuturesContractSpecUseCase,
    private val deleteFuturesContractSpec: DeleteFuturesContractSpecUseCase
) : ViewModel() {

    val uiState: StateFlow<FuturesContractSpecsUiState> = specRepository.observeAll()
        .map { FuturesContractSpecsUiState(isLoading = false, specs = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FuturesContractSpecsUiState())

    /** 修改乘數、每口原始保證金、期交所代碼（空白代表不自動抓）與是否自動更新原始保證金（卡 30） */
    fun save(
        spec: FuturesContractSpec,
        multiplierText: String,
        marginText: String,
        quoteCodeText: String,
        marginAutoUpdate: Boolean,
        feeText: String,
        taxRateText: String,
        onResult: (String?) -> Unit
    ) {
        launchHedgeInput(onResult) {
            updateFuturesContractSpec(
                spec.copy(
                    multiplier = HedgeInputParser.wholeNumber(multiplierText, "契約乘數"),
                    originalMarginPerLot = HedgeInputParser.wholeNumber(marginText, "每口原始保證金", emptyAs = 0L),
                    quoteCode = quoteCodeText,
                    marginAutoUpdate = marginAutoUpdate,
                    feePerLot = HedgeInputParser.wholeNumber(feeText, "每口手續費", emptyAs = 0L),
                    taxRatePpm = HedgeInputParser.percentToPpm(taxRateText, "期交稅率")
                )
            )
        }
    }

    /** 刪除契約設定；還有部位在用時會被拒絕，原因由 onResult 回報 */
    fun delete(code: String, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) { deleteFuturesContractSpec(code) }
    }
}
