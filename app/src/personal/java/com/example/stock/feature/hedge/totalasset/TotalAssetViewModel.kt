package com.example.stock.feature.hedge.totalasset

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.asset.AssetChartMode
import com.example.stock.core.domain.asset.AssetHistoryPoint
import com.example.stock.core.domain.debt.DebtRepository
import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.HedgeClock
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import com.example.stock.core.domain.model.AssetHistoryRange
import com.example.stock.core.domain.model.AssetSnapshot
import com.example.stock.core.domain.totalasset.DebtRecalculationDay
import com.example.stock.core.domain.totalasset.DeleteOtherAssetUseCase
import com.example.stock.core.domain.totalasset.NetWorthGoalCalculator
import com.example.stock.core.domain.totalasset.ObserveMultiAccountTrendUseCase
import com.example.stock.core.domain.totalasset.OtherAsset
import com.example.stock.core.domain.totalasset.OtherAssetCalculator
import com.example.stock.core.domain.totalasset.OtherAssetRemoval
import com.example.stock.core.domain.totalasset.OtherAssetRepository
import com.example.stock.core.domain.totalasset.RecordTotalAssetSnapshotUseCase
import com.example.stock.core.domain.totalasset.SaveOtherAssetUseCase
import com.example.stock.core.domain.totalasset.TotalAssetCalculator
import com.example.stock.core.domain.totalasset.TotalAssetChartCalculator
import com.example.stock.core.domain.totalasset.TotalAssetChartValue
import com.example.stock.core.domain.totalasset.TotalAssetRange
import com.example.stock.core.domain.totalasset.TotalAssetDisplayPreferences
import com.example.stock.core.domain.totalasset.TotalAssetFlowSource
import com.example.stock.core.domain.totalasset.TotalAssetHistory
import com.example.stock.core.domain.totalasset.TotalAssetHistoryFilter
import com.example.stock.core.domain.totalasset.TotalAssetManualEntry
import com.example.stock.core.domain.totalasset.TotalAssetRepository
import com.example.stock.core.domain.totalasset.TotalAssetReturnCalculator
import com.example.stock.core.domain.totalasset.TotalAssetSnapshot
import com.example.stock.core.domain.widget.AssetWidgetUpdater
import com.example.stock.feature.hedge.common.HedgeInputParser
import com.example.stock.feature.hedge.common.launchHedgeInput
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate

/**
 * 整體資產頁（2026-12-18）：期貨權益數＋現金＋選的帳戶股票現值，看區間漲跌 %（可扣掉出入金）；
 * 下面另有多帳戶走勢（選的帳戶首頁資產走勢加總）。
 * 打開時先存今天一筆（同一天覆蓋）；改帳戶選擇後也重存今天，之前的日子不動。
 */
@HiltViewModel
class TotalAssetViewModel @Inject constructor(
    private val repository: TotalAssetRepository,
    private val spotHoldingsSource: SpotHoldingsSource,
    private val recordSnapshot: RecordTotalAssetSnapshotUseCase,
    debtRepository: DebtRepository,
    futuresCashTransferRepository: FuturesCashTransferRepository,
    totalAssetFlowSource: TotalAssetFlowSource,
    private val displayPreferences: TotalAssetDisplayPreferences,
    observeMultiAccountTrend: ObserveMultiAccountTrendUseCase,
    otherAssetRepository: OtherAssetRepository,
    private val saveOtherAssetUseCase: SaveOtherAssetUseCase,
    private val deleteOtherAssetUseCase: DeleteOtherAssetUseCase,
    private val widgetUpdater: AssetWidgetUpdater,
    private val clock: HedgeClock
) : ViewModel() {

    /** 圖的選項：區間、畫資產還是淨值；多帳戶走勢的區間和模式（2026-12-18） */
    private data class ChartOptions(
        val range: TotalAssetRange = TotalAssetRange.MONTH,
        val value: TotalAssetChartValue = TotalAssetChartValue.ASSET,
        val multiRange: AssetHistoryRange = AssetHistoryRange.MONTH,
        val multiMode: AssetChartMode = AssetChartMode.TOTAL_ASSETS
    )

    private val options = MutableStateFlow(ChartOptions())

    /** 實際採用的帳戶（整體資產和多帳戶走勢共用同一個多選） */
    private val effectiveAccountIds = combine(
        repository.observeSelectedAccountIds(),
        spotHoldingsSource.observeAccounts()
    ) { selected, accounts -> TotalAssetCalculator.effectiveAccountIds(accounts, selected) }
        .distinctUntilChanged()

    /** 算進整體資產的出入金：選的帳戶＋期貨出入金（2026-12-18）＋其他資產從 0 變有、變 0（2026-12-24） */
    private val flows = combine(
        totalAssetFlowSource.observeAccountFlows(),
        futuresCashTransferRepository.observeAll(),
        effectiveAccountIds,
        otherAssetRepository.observeAll()
    ) { accountFlows, transfers, ids, others ->
        TotalAssetReturnCalculator.selectFlows(accountFlows, transfers, ids, others)
    }

    /** 多帳戶走勢：關掉時不讀 */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val multiTrend = combine(displayPreferences.showMultiAccountTrendFlow, effectiveAccountIds) { show, ids ->
        if (show) ids else null
    }.distinctUntilChanged().flatMapLatest { ids ->
        if (ids == null) flowOf(emptyList<AssetSnapshot>()) else observeMultiAccountTrend(ids)
    }

    /**
     * @param recorded App 自動存的紀錄，已經加上那天的其他資產
     * @param merged 合併手動紀錄後的全部紀錄（2026-12-22，同一天用手動那筆）
     */
    private data class Records(
        val recorded: List<TotalAssetSnapshot>,
        val merged: List<TotalAssetSnapshot>,
        val otherAssets: List<OtherAsset>,
        val removals: List<OtherAssetRemoval>
    )

    private val records = combine(
        repository.observeSnapshots(),
        repository.observeManualEntries(),
        otherAssetRepository.observeAll()
    ) { stored, manual, others ->
        val recorded = OtherAssetCalculator.fill(stored, others)
        Records(
            recorded = recorded,
            merged = TotalAssetHistory.merge(recorded, manual),
            otherAssets = others,
            removals = OtherAssetCalculator.removals(others)
        )
    }

    private val baseState: Flow<TotalAssetUiState> = combine(
        records,
        repository.observeSelectedAccountIds(),
        spotHoldingsSource.observeAccounts(),
        debtRepository.observeAll(),
        options
    ) { all, selected, accounts, debts, chartOptions ->
        // v26 以前存的點、沒填負債的手動點：用現在的負債紀錄推回那天
        val filled = TotalAssetCalculator.fillMissingDebt(all.merged, debts)
        val today = clock.today()
        val points = TotalAssetChartCalculator.inRange(filled, chartOptions.range, today)
        val effective = TotalAssetCalculator.effectiveAccountIds(accounts, selected)
        TotalAssetUiState(
            isLoaded = true,
            today = today,
            range = chartOptions.range,
            points = points,
            percents = TotalAssetChartCalculator.percentSeries(points, chartOptions.value, all.removals),
            comparableAmounts = TotalAssetChartCalculator.comparableValues(points, chartOptions.value, all.removals),
            periodChange = TotalAssetChartCalculator.periodChange(points, chartOptions.value, all.removals),
            // 「今天」區塊看組成，只用 App 自動存的（手動紀錄沒有期貨、現金、股票的組成）
            latest = TotalAssetCalculator.fillMissingDebt(all.recorded, debts).maxByOrNull { it.date },
            history = filled.sortedByDescending { it.date },
            recorded = all.recorded,
            accounts = TotalAssetCalculator.selectableAccounts(accounts).map {
                TotalAssetAccountRow(
                    accountId = it.id,
                    name = it.name,
                    checked = it.id in effective,
                    hasCash = it.cashManagementEnabled
                )
            },
            followsAllAccounts = selected == null,
            chartValue = chartOptions.value,
            otherAssets = all.otherAssets.filter { it.isActive },
            debtRecords = debts
        )
    }

    /**
     * 淨值目標（2026-12-19）：用全部的點（負債補好），不受圖的區間影響
     */
    private val goalState = combine(
        records,
        debtRepository.observeAll(),
        displayPreferences.netWorthGoalFlow
    ) { all, debts, goalValue ->
        // 2026-12-22：手動補的點也算，補了以前的月份就不用等滿 60 天
        val points = TotalAssetCalculator.fillMissingDebt(all.merged, debts)
        goalValue to NetWorthGoalCalculator.progress(goalValue, points, all.removals)
    }

    val uiState: StateFlow<TotalAssetUiState> = combine(
        baseState,
        flows,
        displayPreferences.flowAdjustedFlow,
        displayPreferences.showMultiAccountTrendFlow,
        combine(multiTrend, options, records) { trend, chartOptions, all -> Triple(trend, chartOptions, all.removals) }
    ) { base, selectedFlows, flowAdjusted, showMulti, (trend, chartOptions, removals) ->
        val adjusted = TotalAssetReturnCalculator.adjust(base.points, selectedFlows, base.chartValue, removals)
        base.copy(
            flowAdjusted = flowAdjusted,
            // 扣掉出入金時圖畫時間加權的累積報酬 %；不扣時維持相對第一天的漲跌 %
            percents = if (flowAdjusted) adjusted.percents else base.percents,
            adjustedChange = adjusted.change,
            showMultiAccountTrend = showMulti,
            multiTrendPoints = chartOptions.multiRange.filter(trend, clock.today()).map {
                AssetHistoryPoint(date = it.date, totalAssets = it.totalAssets, investedCapital = it.investedCapital)
            },
            multiTrendRange = chartOptions.multiRange,
            multiTrendMode = chartOptions.multiMode
        )
    }.combine(goalState) { state, (goalValue, progress) ->
        state.copy(netWorthGoal = goalValue, goalProgress = progress)
    }.combine(displayPreferences.historyFilterFlow) { state, filter ->
        state.copy(historyFilter = filter)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), TotalAssetUiState())

    init {
        recordToday()
    }

    fun selectRange(newRange: TotalAssetRange) {
        options.update { it.copy(range = newRange) }
    }

    fun selectChartValue(value: TotalAssetChartValue) {
        options.update { it.copy(value = value) }
    }

    /** 區間漲跌要不要扣掉出入金（存起來，下次打開一樣） */
    fun setFlowAdjusted(enabled: Boolean) {
        viewModelScope.launch { displayPreferences.setFlowAdjusted(enabled) }
    }

    /** 顯示或收起多帳戶走勢（存起來） */
    fun setShowMultiAccountTrend(show: Boolean) {
        viewModelScope.launch { displayPreferences.setShowMultiAccountTrend(show) }
    }

    /** 存淨值目標：填「萬」，空白代表清掉；不合理時 onResult 收到錯誤訊息 */
    fun saveNetWorthGoal(wanText: String, onResult: (String?) -> Unit) {
        launchHedgeInput(onResult) {
            val goal = if (wanText.isBlank()) {
                null
            } else {
                val wan = HedgeInputParser.wholeNumber(wanText, "目標")
                if (wan <= 0L || wan > MAX_GOAL_WAN) throw HedgeInputException("目標要在 1 到 $MAX_GOAL_WAN 萬之間")
                wan * 10_000L
            }
            displayPreferences.setNetWorthGoal(goal)
        }
    }

    /** 歷史清單的篩選（存起來，下次打開一樣） */
    fun selectHistoryFilter(filter: TotalAssetHistoryFilter) {
        viewModelScope.launch { displayPreferences.setHistoryFilter(filter) }
    }

    /**
     * 存一筆手動紀錄（2026-12-22）：資產合計必填；負債空白存成沒填，用負債紀錄推回那天（2026-12-24），填 0 就是 0。
     * @param previousDate 編輯時原本的日期（改日期時把原本那天拿掉）；新增時 null
     */
    fun saveManualEntry(
        date: LocalDate,
        totalText: String,
        debtText: String,
        previousDate: LocalDate?,
        onResult: (String?) -> Unit
    ) {
        launchHedgeInput(onResult) {
            val entry = TotalAssetManualEntry(
                date = date,
                total = HedgeInputParser.wholeNumber(totalText, "資產合計"),
                debt = if (debtText.isBlank()) null else HedgeInputParser.wholeNumber(debtText, "負債")
            )
            TotalAssetHistory.validate(entry, clock.today())
            repository.saveManualEntry(entry, previousDate)
        }
    }

    /** 刪掉那天的手動紀錄；那天有 App 自動存的紀錄時，圖改用它 */
    fun deleteManualEntry(date: LocalDate) {
        viewModelScope.launch { repository.deleteManualEntry(date) }
    }

    /** 新增（id = null）或修改一項其他資產（2026-12-24）；不合理時 onResult 收到錯誤訊息 */
    fun saveOtherAsset(
        id: Long?,
        name: String,
        amountText: String,
        startDate: LocalDate,
        isCash: Boolean,
        onResult: (String?) -> Unit
    ) {
        launchHedgeInput(onResult) {
            saveOtherAssetUseCase(id, name, HedgeInputParser.wholeNumber(amountText, "金額"), startDate, isCash)
            updateWidget()
        }
    }

    /** @param includePast 連過去一起刪；否則從今天起不算 */
    fun deleteOtherAsset(id: Long, includePast: Boolean) {
        viewModelScope.launch {
            deleteOtherAssetUseCase(id, includePast)
            updateWidget()
        }
    }

    /** 重算負債（2026-12-24）：把確認過的那幾天換成預覽上的數字，存好才呼叫 onSaved */
    fun recalculateDebts(days: List<DebtRecalculationDay>, onSaved: () -> Unit) {
        viewModelScope.launch {
            repository.updateRecordedDebts(days)
            onSaved()
        }
    }

    fun selectMultiTrendRange(range: AssetHistoryRange) {
        options.update { it.copy(multiRange = range) }
    }

    fun selectMultiTrendMode(mode: AssetChartMode) {
        options.update { it.copy(multiMode = mode) }
    }

    /** 勾／取消一個帳戶；第一次改的時候，把「全部」換成明確的清單 */
    fun setAccountChecked(accountId: Long, checked: Boolean) {
        viewModelScope.launch {
            val accounts = spotHoldingsSource.observeAccounts().first()
            val current = TotalAssetCalculator.effectiveAccountIds(accounts, repository.observeSelectedAccountIds().first())
            val next = if (checked) current + accountId else current - accountId
            repository.setSelectedAccountIds(next)
            recordTodayNow()
        }
    }

    /** 回到預設：全部新台幣帳戶（之後新增的帳戶也自動算） */
    fun followAllAccounts() {
        viewModelScope.launch {
            repository.setSelectedAccountIds(null)
            recordTodayNow()
        }
    }

    private fun recordToday() {
        viewModelScope.launch { recordTodayNow() }
    }

    private companion object {
        /** 目標最多填 100 億（100 萬萬），避免打錯一長串 */
        const val MAX_GOAL_WAN = 1_000_000L
    }

    /** 桌面小工具的淨值也算其他資產，改了就重畫；重畫失敗不影響存檔 */
    private suspend fun updateWidget() {
        try {
            widgetUpdater.updateAll()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("TotalAssetViewModel", "更新桌面小工具失敗", e)
        }
    }

    private suspend fun recordTodayNow() {
        try {
            recordSnapshot()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("TotalAssetViewModel", "存整體資產失敗", e)
        }
    }
}
