package com.example.stock.feature.hedge.futures

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.calc.FuturesPositionOrdering
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import com.example.stock.core.domain.hedge.repository.FuturesDisplayPreferences
import com.example.stock.core.domain.hedge.repository.FuturesManualPriceRepository
import com.example.stock.core.domain.hedge.repository.FuturesPositionRepository
import com.example.stock.core.domain.hedge.repository.FuturesQuoteRepository
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.usecase.AddFuturesPositionUseCase
import com.example.stock.core.domain.hedge.usecase.CloseFuturesPositionUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveFuturesPositionsUseCase
import com.example.stock.core.domain.hedge.usecase.PollFuturesIntradayUseCase
import com.example.stock.core.domain.hedge.usecase.SetFuturesManualPriceUseCase
import com.example.stock.core.domain.hedge.usecase.UpdateFuturesPositionUseCase
import com.example.stock.feature.hedge.common.HedgeInputParser
import com.example.stock.feature.hedge.common.launchHedgeInput
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import javax.inject.Inject

@HiltViewModel
class FuturesPositionsViewModel @Inject constructor(
    observeFuturesPositions: ObserveFuturesPositionsUseCase,
    specRepository: FuturesContractSpecRepository,
    manualPriceRepository: FuturesManualPriceRepository,
    futuresQuoteRepository: FuturesQuoteRepository,
    private val positionRepository: FuturesPositionRepository,
    private val addFuturesPosition: AddFuturesPositionUseCase,
    private val updateFuturesPosition: UpdateFuturesPositionUseCase,
    private val closeFuturesPosition: CloseFuturesPositionUseCase,
    private val setFuturesManualPrice: SetFuturesManualPriceUseCase,
    private val clock: HedgeClock,
    private val pollIntraday: PollFuturesIntradayUseCase,
    private val displayPreferences: FuturesDisplayPreferences
) : ViewModel() {

    val uiState: StateFlow<FuturesPositionsUiState> = combine(
        observeFuturesPositions(),
        specRepository.observeAll(),
        manualPriceRepository.observeAll(),
        futuresQuoteRepository.observeAll(),
        displayPreferences.groupedFlow
    ) { valuations, specs, manualPrices, quotes, grouped ->
        FuturesPositionsUiState(
            isLoading = false,
            // 2026-12-15：照一口的合約價值小到大（小型0050、微台、小台、大台）
            open = FuturesPositionOrdering.byContractValue(valuations.filter { it.position.isOpen }),
            // 已平倉的清單：最近出場的在最上面
            closed = valuations.filter { !it.position.isOpen }.sortedByDescending { it.position.closeDate },
            specs = specs,
            manualPrices = manualPrices,
            quotes = quotes,
            today = clock.today(),
            grouped = grouped
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        FuturesPositionsUiState(today = clock.today())
    )

    /** 彙總／明細切換，記在設定裡（雜項 28） */
    fun setGrouped(grouped: Boolean) {
        viewModelScope.launch { displayPreferences.setGrouped(grouped) }
    }

    /** 雜項 24 第二段：期貨部位頁看得到的時候，交易時段每 1 分鐘抓一次期交所即時價（畫面用 repeatOnLifecycle 呼叫） */
    suspend fun pollFuturesIntraday() {
        pollIntraday()
    }

    /** 新增或修改部位。數字欄位在這裡轉換，數值範圍由 UseCase 驗證 */
    fun savePosition(form: FuturesPositionForm, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) {
            val position = FuturesPosition(
                id = form.editingId ?: 0L,
                contractCode = form.contractCode,
                contractMonth = form.contractMonth.trim(),
                side = form.side,
                lots = HedgeInputParser.wholeNumber(form.lotsText, "口數"),
                openDate = form.openDate,
                openPriceTimes100 = HedgeInputParser.priceTimes100(form.openPriceText, "進場價"),
                // 卡 31：新增時手續費、期交稅分兩欄輸入，存成合計；編輯既有部位時 openTax 是空的
                openFeeAndTax = HedgeInputParser.wholeNumber(form.openFee.text, "進場手續費", emptyAs = 0L) +
                    HedgeInputParser.wholeNumber(form.openTax.text, "進場期交稅", emptyAs = 0L),
                closeDate = if (form.isClosed) form.closeDate else null,
                closePriceTimes100 = if (form.isClosed) {
                    HedgeInputParser.priceTimes100(form.closePriceText, "出場價")
                } else {
                    null
                },
                closeFeeAndTax = if (form.isClosed) {
                    HedgeInputParser.wholeNumber(form.closeFeeText, "出場手續費稅", emptyAs = 0L)
                } else {
                    null
                },
                note = form.note.trim(),
                dividendAdjustment = HedgeInputParser.wholeNumber(form.dividendText, "除息扣款", emptyAs = 0L)
            )
            if (form.editingId == null) addFuturesPosition(position) else updateFuturesPosition(position)
        }
    }

    /** 平倉（可部分平倉） */
    fun closePosition(
        positionId: Long,
        lotsText: String,
        closeDate: LocalDate,
        priceText: String,
        feeText: String,
        taxText: String,
        onResult: (String?) -> Unit
    ) {
        launchHedgeInput(onResult) {
            closeFuturesPosition(
                positionId = positionId,
                closeLots = HedgeInputParser.wholeNumber(lotsText, "平倉口數"),
                closeDate = closeDate,
                closePriceTimes100 = HedgeInputParser.priceTimes100(priceText, "出場價"),
                closeFeeAndTax = HedgeInputParser.wholeNumber(feeText, "出場手續費", emptyAs = 0L) +
                    HedgeInputParser.wholeNumber(taxText, "出場期交稅", emptyAs = 0L)
            )
        }
    }

    /** 輸入某個「契約＋月份」的手動現價 */
    fun setManualPrice(contractCode: String, contractMonth: String, priceText: String, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) {
            setFuturesManualPrice(contractCode, contractMonth, HedgeInputParser.priceTimes100(priceText, "現價"))
        }
    }

    /** 清除手動現價，改回用概估或進場價 */
    fun clearManualPrice(contractCode: String, contractMonth: String) {
        launchHedgeInput(onResult = {}) {
            setFuturesManualPrice(contractCode, contractMonth, null)
        }
    }

    fun deletePosition(positionId: Long) {
        viewModelScope.launch { positionRepository.delete(positionId) }
    }
}
