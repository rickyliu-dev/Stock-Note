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
import com.example.stock.core.domain.totalasset.EstimateTotalAssetHistoryUseCase
import com.example.stock.core.domain.totalasset.NetWorthGoalCalculator
import com.example.stock.core.domain.totalasset.ObserveMultiAccountTrendUseCase
import com.example.stock.core.domain.totalasset.RecordTotalAssetSnapshotUseCase
import com.example.stock.core.domain.totalasset.TotalAssetCalculator
import com.example.stock.core.domain.totalasset.TotalAssetChartCalculator
import com.example.stock.core.domain.totalasset.TotalAssetChartValue
import com.example.stock.core.domain.totalasset.TotalAssetRange
import com.example.stock.core.domain.totalasset.TotalAssetDisplayPreferences
import com.example.stock.core.domain.totalasset.TotalAssetFlowSource
import com.example.stock.core.domain.totalasset.TotalAssetRepository
import com.example.stock.core.domain.totalasset.TotalAssetReturnCalculator
import com.example.stock.core.domain.totalasset.TotalAssetSnapshot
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

/**
 * 整體資產頁（2026-12-18）：期貨權益數＋現金＋選的帳戶股票現值，看區間漲跌 %（可扣掉入出金）；
 * 下面另有多帳戶走勢（選的帳戶首頁資產走勢加總）。
 * 打開時先存今天一筆（同一天覆蓋）；改帳戶選擇後也重存今天，之前的日子不動。
 * 2026-12-19：第一筆真實紀錄以前的日子往前推估（EstimateTotalAssetHistoryUseCase），畫成虛線。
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
    estimateHistory: EstimateTotalAssetHistoryUseCase,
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

    /** 算進整體資產的入出金：選的帳戶＋期貨出入金（2026-12-18） */
    private val flows = combine(
        totalAssetFlowSource.observeAccountFlows(),
        futuresCashTransferRepository.observeAll(),
        effectiveAccountIds
    ) { accountFlows, transfers, ids -> TotalAssetReturnCalculator.selectFlows(accountFlows, transfers, ids) }

    /** 多帳戶走勢：關掉時不讀 */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val multiTrend = combine(displayPreferences.showMultiAccountTrendFlow, effectiveAccountIds) { show, ids ->
        if (show) ids else null
    }.distinctUntilChanged().flatMapLatest { ids ->
        if (ids == null) flowOf(emptyList<AssetSnapshot>()) else observeMultiAccountTrend(ids)
    }

    /**
     * 真實紀錄＋往前推估的點（2026-12-19）：第一筆真實紀錄以前的日子用帳戶走勢、負債和期貨紀錄推估，
     * 推估的點 estimated = true，不存資料庫
     */
    private val allSnapshots: Flow<List<TotalAssetSnapshot>> = combine(
        repository.observeSnapshots(),
        estimateHistory(effectiveAccountIds)
    ) { real, estimated -> (estimated + real).sortedBy { it.date } }

    private val baseState: Flow<TotalAssetUiState> = combine(
        allSnapshots,
        repository.observeSelectedAccountIds(),
        spotHoldingsSource.observeAccounts(),
        debtRepository.observeAll(),
        options
    ) { snapshots, selected, accounts, debts, chartOptions ->
        // v26 以前存的點沒有負債：用現在的負債紀錄推回那天
        val filled = TotalAssetCalculator.fillMissingDebt(snapshots, debts)
        val points = TotalAssetChartCalculator.inRange(filled, chartOptions.range, clock.today())
        val effective = TotalAssetCalculator.effectiveAccountIds(accounts, selected)
        TotalAssetUiState(
            isLoaded = true,
            range = chartOptions.range,
            points = points,
            percents = TotalAssetChartCalculator.percentSeries(points, chartOptions.value),
            periodChange = TotalAssetChartCalculator.periodChange(points, chartOptions.value),
            latest = filled.filter { !it.estimated }.maxByOrNull { it.date },
            estimatedCount = points.count { it.estimated },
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
            hasDebtRecords = debts.isNotEmpty()
        )
    }

    /**
     * 淨值目標（2026-12-19）：用全部的點（含往前推估的，負債補好），不受圖的區間影響
     */
    private val goalState = combine(
        allSnapshots,
        debtRepository.observeAll(),
        displayPreferences.netWorthGoalFlow
    ) { snapshots, debts, goalValue ->
        goalValue to NetWorthGoalCalculator.progress(goalValue, TotalAssetCalculator.fillMissingDebt(snapshots, debts))
    }

    val uiState: StateFlow<TotalAssetUiState> = combine(
        baseState,
        flows,
        displayPreferences.flowAdjustedFlow,
        displayPreferences.showMultiAccountTrendFlow,
        combine(multiTrend, options) { trend, chartOptions -> trend to chartOptions }
    ) { base, selectedFlows, flowAdjusted, showMulti, (trend, chartOptions) ->
        val adjusted = TotalAssetReturnCalculator.adjust(base.points, selectedFlows, base.chartValue)
        base.copy(
            flowAdjusted = flowAdjusted,
            // 扣掉入出金時圖畫時間加權的累積報酬 %；不扣時維持相對第一天的漲跌 %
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

    /** 區間漲跌要不要扣掉入出金（存起來，下次打開一樣） */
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
