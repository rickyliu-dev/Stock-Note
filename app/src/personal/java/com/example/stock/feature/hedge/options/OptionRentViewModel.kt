package com.example.stock.feature.hedge.options

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.model.OptionBuyBackInput
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.HedgeSymbolRow
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.CoreSpotBuyWriter
import com.example.stock.core.domain.hedge.repository.FuturesDisplayPreferences
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.OptionRentConfigRepository
import com.example.stock.core.domain.hedge.repository.OptionSpreadRepository
import com.example.stock.core.domain.hedge.repository.TaiexIndexRepository
import com.example.stock.core.domain.hedge.usecase.AddOptionIncomeTransferUseCase
import com.example.stock.core.domain.hedge.usecase.DeleteOptionIncomeTransferUseCase
import com.example.stock.core.domain.hedge.usecase.GetDefaultTransferAccountUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeCashAccountsUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveHedgeSymbolsUseCase
import com.example.stock.core.domain.hedge.usecase.ObserveOptionRentUseCase
import com.example.stock.core.domain.hedge.usecase.RecordOptionBuyBackUseCase
import com.example.stock.core.domain.hedge.usecase.SaveOptionSpreadUseCase
import com.example.stock.core.domain.hedge.usecase.UpdateOptionRentConfigUseCase
import com.example.stock.feature.hedge.common.HedgeInputParser
import com.example.stock.feature.hedge.common.launchHedgeInput
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/** 選擇權收租頁（卡 57） */
@HiltViewModel
class OptionRentViewModel @Inject constructor(
    observeOptionRent: ObserveOptionRentUseCase,
    observeHedgeSymbols: ObserveHedgeSymbolsUseCase,
    private val saveSpread: SaveOptionSpreadUseCase,
    private val updateConfig: UpdateOptionRentConfigUseCase,
    private val addTransfer: AddOptionIncomeTransferUseCase,
    private val recordBuyBackUseCase: RecordOptionBuyBackUseCase,
    private val deleteTransferUseCase: DeleteOptionIncomeTransferUseCase,
    private val coreSpotBuyWriter: CoreSpotBuyWriter,
    private val spreadRepository: OptionSpreadRepository,
    private val configRepository: OptionRentConfigRepository,
    private val clock: HedgeClock,
    private val indexRepository: TaiexIndexRepository,
    observeCashAccounts: ObserveHedgeCashAccountsUseCase,
    private val getDefaultTransferAccount: GetDefaultTransferAccountUseCase,
    private val displayPreferences: FuturesDisplayPreferences
) : ViewModel() {

    /** 抓指數的進行狀態：first = 正在抓，second = 上次失敗的說明 */
    private val indexStatus = MutableStateFlow<Pair<Boolean, String?>>(false to null)

    val uiState: StateFlow<OptionRentUiState> = combine(
        observeOptionRent(),
        observeHedgeSymbols(),
        indexRepository.reading,
        indexStatus,
        // combine 最多吃 5 個參數：現金帳戶和已平倉彙總設定先合成一組
        combine(observeCashAccounts(), displayPreferences.optionClosedGroupedFlow) { accounts, grouped -> accounts to grouped }
    ) { overview, symbols, index, status, (cashAccounts, closedGrouped) ->
        OptionRentUiState(
            index = index,
            isRefreshingIndex = status.first,
            indexError = status.second,
            overview = overview,
            buyBackCandidates = symbols.groups
                .flatMap { it.rows }
                .filter { it.isHedgeCurrency && (it.hasHolding || it.includeInExposure) },
            accountNames = symbols.groups.associate { it.accountId to it.accountName },
            cashAccounts = cashAccounts.filter { it.included },
            closedGrouped = closedGrouped
        )
    }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), OptionRentUiState())

    init {
        // 打開避險頁時抓一次；一分鐘內抓過就不再抓
        refreshIndex(minAgeSeconds = 60L)
    }

    fun today(): LocalDate = clock.today()

    /** 「同時記期貨出金」預設帶入的現金帳戶：和期貨出入金頁同一個規則 */
    fun loadDefaultTransferAccount(onLoaded: (Long?) -> Unit) {
        viewModelScope.launch { onLoaded(getDefaultTransferAccount()) }
    }

    /** 已平倉表格的彙總／明細，記在設定裡 */
    fun setClosedGrouped(grouped: Boolean) {
        viewModelScope.launch { displayPreferences.setOptionClosedGrouped(grouped) }
    }

    /** 抓最新加權指數；失敗只記下說明，不影響其他報價更新 */
    fun refreshIndex(minAgeSeconds: Long = 0L) {
        if (indexStatus.value.first) return
        indexStatus.value = true to indexStatus.value.second
        viewModelScope.launch {
            val error = indexRepository.refresh(minAgeSeconds)
            indexStatus.value = false to error
        }
    }

    /** 抓不到時手動輸入指數 */
    fun setManualIndex(text: String, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) {
            val times100 = HedgeInputParser.priceTimes100(text, "加權指數")
            if (times100 <= 0L) throw HedgeInputException("加權指數要大於 0")
            indexRepository.setManual(java.math.BigDecimal.valueOf(times100, 2))
            indexStatus.value = false to null
        }
    }

    /** 新增、修改或平倉一筆價差 */
    fun save(input: OptionSpreadInput, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) { saveSpread(input.toSpread()) }
    }

    fun deleteSpread(id: Long) {
        viewModelScope.launch { spreadRepository.delete(id) }
    }

    fun saveConfig(form: OptionRentConfigForm, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) {
            updateConfig(
                OptionRentConfig(
                    pointValue = HedgeInputParser.wholeNumber(form.pointValue, "每點金額"),
                    strikeDistanceBp = HedgeInputParser.percentToBp(form.distance, "履約價距離幅度"),
                    lossShareBp = HedgeInputParser.percentToBp(form.lossShare, "虧損佔比上限"),
                    takeProfitMultipleTimes100 = HedgeInputParser.priceTimes100(form.multiple, "取利倍數"),
                    takeProfitSpendBp = HedgeInputParser.percentToBp(form.takeProfitSpend, "取利可花比例"),
                    rentKeepBp = HedgeInputParser.percentToBp(form.rentKeep, "收租留存比例"),
                    rentBuyBackBp = HedgeInputParser.percentToBp(form.rentBuyBack, "收租買回比例"),
                    donationYearlyTarget = HedgeInputParser.wholeNumber(form.donationTarget, "每年捐款目標"),
                    strikeIntervalPoints = HedgeInputParser.wholeNumber(form.strikeInterval, "履約價間距"),
                    donationStartYear = form.donationStartYear.trim().takeIf { it.isNotEmpty() }
                        ?.let { HedgeInputParser.wholeNumber(it, "捐款起始年").coerceAtMost(Int.MAX_VALUE.toLong()).toInt() }
                )
            )
        }
    }

    /** 記錄（或修改）這組的取利；每組只有一筆取利 */
    fun recordTakeProfit(spread: OptionSpread, date: LocalDate, amountText: String, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) {
            saveSpread(
                spread.copy(
                    takeProfitDate = date,
                    takeProfitAmount = HedgeInputParser.wholeNumber(amountText, "取利實收")
                )
            )
        }
    }

    /** 清掉這組的取利（記錯時用） */
    fun clearTakeProfit(spread: OptionSpread, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) {
            saveSpread(spread.copy(takeProfitDate = null, takeProfitAmount = null))
        }
    }

    fun resetConfig() {
        viewModelScope.launch { configRepository.reset() }
    }

    fun recordTransfer(
        date: LocalDate,
        kind: OptionIncomeTransferKind,
        amountText: String,
        note: String,
        withFuturesWithdrawal: Boolean,
        cashAccountId: Long?,
        onResult: (String?) -> Unit
    ) {
        launchHedgeInput(onResult) {
            val transfer = OptionIncomeTransfer(
                date = date,
                kind = kind,
                amount = HedgeInputParser.wholeNumber(amountText, "金額"),
                note = note.trim()
            )
            val accountId = if (withFuturesWithdrawal) {
                cashAccountId ?: throw HedgeInputException("請選期貨出金要進哪個現金帳戶，或取消勾選「同時記期貨出金」")
            } else {
                null
            }
            addTransfer(transfer, accountId)
        }
    }

    /** 記錄收租買回：同時寫進核心那個帳戶的現貨買進；手續費空白時自動估 */
    fun recordBuyBack(
        date: LocalDate,
        candidate: HedgeSymbolRow?,
        priceText: String,
        sharesText: String,
        feeText: String,
        note: String,
        onResult: (String?) -> Unit
    ) {
        launchHedgeInput(onResult) {
            val picked = candidate ?: throw HedgeInputException("請選要買回的標的")
            recordBuyBackUseCase(
                OptionBuyBackInput(
                    date = date,
                    accountId = picked.accountId,
                    symbol = picked.symbol,
                    name = picked.name,
                    priceTimes100 = HedgeInputParser.priceTimes100(priceText, "成交價"),
                    shares = HedgeInputParser.wholeNumber(sharesText, "股數"),
                    fee = feeText.trim().takeIf { it.isNotEmpty() }?.let { HedgeInputParser.wholeNumber(it, "手續費") },
                    note = note
                )
            )
        }
    }

    /** 照台股設定估手續費；成交價或股數還沒填好時回傳 null */
    suspend fun estimateBuyBackFee(symbol: String, priceText: String, sharesText: String): Long? {
        val price = runCatching { HedgeInputParser.priceTimes100(priceText, "成交價") }.getOrNull() ?: return null
        val shares = runCatching { HedgeInputParser.wholeNumber(sharesText, "股數") }.getOrNull() ?: return null
        if (price <= 0L || shares <= 0L || shares > Int.MAX_VALUE) return null
        return coreSpotBuyWriter.estimateFee(symbol, price, shares)
    }

    /** 刪除可花／買回／捐款紀錄；買回會連同核心那筆現貨買進一起刪 */
    fun deleteTransfer(id: Long) {
        viewModelScope.launch { deleteTransferUseCase(id) }
    }
}
