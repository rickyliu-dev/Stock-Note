package com.example.stock.feature.hedge.overview

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.stock.core.domain.hedge.model.FuturesDividendReminder
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.decision.HedgeDecisionKind
import com.example.stock.core.domain.hedge.decision.HedgeDecisionText
import com.example.stock.core.domain.hedge.model.HedgeRatioPreset
import com.example.stock.core.domain.hedge.model.HedgeWithdrawPreset
import com.example.stock.core.domain.hedge.model.MarginPrefill
import com.example.stock.core.ui.component.jsonSaver
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeRoutes
import com.example.stock.feature.hedge.common.HedgeScaffold
import com.example.stock.feature.hedge.common.HedgeSectionCard
import com.example.stock.feature.hedge.common.HedgeTabSwitcher
import com.example.stock.feature.hedge.margin.MarginRecordDialog
import com.example.stock.feature.hedge.options.OptionBudgetDetail
import com.example.stock.feature.hedge.options.OptionCashDetail
import com.example.stock.feature.hedge.options.OptionDonationDetail
import com.example.stock.feature.hedge.options.OptionPositionsDetail
import com.example.stock.feature.hedge.options.OptionRentDialogState
import com.example.stock.feature.hedge.options.OptionRentDialogs
import com.example.stock.feature.hedge.options.OptionRentUiState
import com.example.stock.feature.hedge.options.OptionRentViewModel
import com.example.stock.feature.hedge.options.rememberOptionRentDialogState
import com.example.stock.feature.hedge.transfers.FuturesCashTransferDialog
import com.example.stock.feature.hedge.transfers.TransferMarginPrefillDialog
import kotlinx.coroutines.launch

/** 避險頁上方的兩個分頁 */
private enum class HedgeTab(val label: String) { FUTURES("期貨"), OPTIONS("選擇權") }

/** 摘要卡點進去的詳細頁（同一個畫面裡切換，左上返回回到摘要） */
private enum class HedgeDetail(val title: String) {
    MAINTENANCE("維持率"),
    RATIO("避險比例"),
    CHECKPOINT("檢查點"),
    RESERVE_POOL("備用金池"),
    OPTION_POSITIONS("持有部位"),
    OPTION_BUDGET("風險預算與組數試算"),
    OPTION_CASH("可用資金"),
    OPTION_DONATION("捐款")
}

/**
 * 避險頁（避險功能架構 8.1；2026-12-14 照設計稿改版）。定位仍是「每週開一次」。
 *
 * 上方分「期貨／選擇權」兩個分頁，各有四張摘要卡只放重點數字，點卡片進詳細頁，
 * 按鈕跟著各自的項目走（維持率→輸入本週維持率、檢查點→記錄再平衡、備用金池→選擇現金帳戶）。
 * 設好就很少動的項目（避險標的、現金帳戶、規則參數、契約設定、選擇權設定、主題顏色）收進右上角齒輪。
 *
 * 計算與功能都沒變，只是重新排版；未到檢查點時仍不顯示建議口數，避免看到數字就想動。
 */
@Composable
fun HedgeOverviewScreen(
    onNavigate: (route: String) -> Unit,
    viewModel: HedgeOverviewViewModel = hiltViewModel(),
    optionViewModel: OptionRentViewModel = hiltViewModel(),
    dividendViewModel: DividendReminderViewModel = hiltViewModel(),
    presetViewModel: HedgeRatioPresetViewModel = hiltViewModel(),
    withdrawPresetViewModel: HedgeWithdrawPresetViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val optionUiState by optionViewModel.uiState.collectAsStateWithLifecycle()
    val dividendUiState by dividendViewModel.uiState.collectAsStateWithLifecycle()
    val presetUiState by presetViewModel.uiState.collectAsStateWithLifecycle()
    val withdrawPresetUiState by withdrawPresetViewModel.uiState.collectAsStateWithLifecycle()

    // 雜項 24 第二段：看得到這頁的時候，期貨交易時段每 1 分鐘更新即時價；離開或切到背景就停止
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, viewModel) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.pollFuturesIntraday() }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(HedgeTab.FUTURES) }
    var detail by rememberSaveable { mutableStateOf<HedgeDetail?>(null) }
    var showMarginDialog by rememberSaveable { mutableStateOf(false) }
    var showRebalanceDialog by rememberSaveable { mutableStateOf(false) }
    // 卡 56：從參考動作記錄出入金
    var transferRequest by rememberSaveable(stateSaver = jsonSaver<TransferRequest?>()) { mutableStateOf<TransferRequest?>(null) }
    var transferPrefill by rememberSaveable(stateSaver = jsonSaver<MarginPrefill?>()) { mutableStateOf<MarginPrefill?>(null) }
    val optionDialogs = rememberOptionRentDialogState()
    // 2026-12-19：切換預設組前問原因（避險決策紀錄）
    var pendingSwitch by rememberSaveable(stateSaver = jsonSaver<PendingPresetSwitch?>()) { mutableStateOf<PendingPresetSwitch?>(null) }

    // 在詳細頁時，系統返回鍵先回到摘要
    BackHandler(enabled = detail != null) { detail = null }

    val refreshQuotes: () -> Unit = {
        // 2026-12-15：順便抓加權指數（收租價差看指數離 SC／BC 幾點）；抓不到只在持有部位提示，不影響其他報價
        optionViewModel.refreshIndex()
        // 配息提醒：順便重抓除息預告，抓不到只在提醒區塊說明
        dividendViewModel.refresh()
        viewModel.refreshQuotes { spot, futures, margins ->
            val spotText = when {
                spot.requestedSymbols.isEmpty() -> "沒有需要更新的現貨"
                spot.failedSymbols.isEmpty() -> "現貨 ${spot.succeededCount} 檔"
                else -> "現貨 ${spot.succeededCount} 檔（${spot.failedSymbols.size} 檔抓不到）"
            }
            val futuresText = when {
                futures.skippedAsFresh -> "、期貨價格 1 小時內已更新過"
                futures.updated.isEmpty() && futures.failed.isEmpty() -> ""
                futures.failed.isEmpty() -> "、期貨 ${futures.updated.size} 筆"
                else -> "、期貨 ${futures.updated.size} 筆（${futures.failed.size} 筆抓不到）"
            }
            val clearedText = if (futures.clearedManual.isEmpty()) "" else
                "。${futures.clearedManual.joinToString("、")} 的手動現價較舊，已改用期交所價格"
            // 雜項 21：已過結算日的月份沒有抓，不算抓不到
            val expiredText = if (futures.expired.isEmpty()) "" else
                "。${futures.expired.joinToString("、")} 已過結算日（預估），不更新價格"
            // 卡 30：原始保證金有變才提示
            val marginText = if (margins.changes.isEmpty()) "" else "。" + margins.changes.joinToString("、") {
                "${it.contractCode} 原始保證金 ${HedgeFormat.money(it.before)} → ${HedgeFormat.money(it.after)}" +
                    "（期交所 ${it.date.monthNumber}/${it.date.dayOfMonth} 公告）"
            }
            scope.launch { snackbarHostState.showSnackbar("已更新$spotText$futuresText$clearedText$expiredText$marginText") }
        }
    }
    val saveSnapshot: () -> Unit = {
        viewModel.saveSnapshot { date ->
            scope.launch { snackbarHostState.showSnackbar("已儲存 $date 的快照") }
        }
    }

    HedgeScaffold(
        title = detail?.title ?: "避險",
        // 避險是底部分頁的第一頁，不顯示返回箭頭；只有點進詳細內容時才有箭頭回到摘要（2026-12-17）
        onBack = if (detail != null) {
            { detail = null }
        } else {
            null
        },
        snackbarHostState = snackbarHostState,
        actions = {
            if (detail == null) {
                IconButton(onClick = { onNavigate(HedgeRoutes.SETTINGS) }) {
                    Icon(Icons.Default.Settings, contentDescription = "避險設定")
                }
            }
        }
    ) { padding ->
        val overview = uiState.overview
        if (overview == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@HedgeScaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (val current = detail) {
                null -> {
                    HedgeTabSwitcher(
                        labels = HedgeTab.entries.map { it.label },
                        selectedIndex = tab.ordinal,
                        onSelect = { tab = HedgeTab.entries[it] }
                    )
                    when (tab) {
                        HedgeTab.FUTURES -> FuturesTab(
                            overview = overview,
                            uiState = uiState,
                            dividendUiState = dividendUiState,
                            onDismissDividend = { dividendViewModel.dismiss(it) },
                            presetUiState = presetUiState,
                            onSelectPreset = { preset ->
                                // 2026-12-19：先問一句原因（選填），確認後才切換並記進決策紀錄；已經是這一組時不動作
                                if (preset.id != presetUiState.state?.selectedId) {
                                    pendingSwitch = PendingPresetSwitch(
                                        kind = HedgeDecisionKind.RATIO,
                                        presetId = preset.id,
                                        presetName = preset.name,
                                        summary = HedgeDecisionText.ratioSummary(preset.lowerBandBp, preset.targetBp, preset.upperBandBp)
                                    )
                                }
                            },
                            withdrawPresetUiState = withdrawPresetUiState,
                            onSelectWithdrawPreset = { preset ->
                                if (preset.id != withdrawPresetUiState.state?.selectedId) {
                                    pendingSwitch = PendingPresetSwitch(
                                        kind = HedgeDecisionKind.WITHDRAW,
                                        presetId = preset.id,
                                        presetName = preset.name,
                                        summary = HedgeDecisionText.withdrawSummary(
                                            preset.maintenanceFloorPct,
                                            preset.maintenanceBasePct,
                                            preset.withdrawTriggerPct
                                        )
                                    )
                                }
                            },
                            onOpen = { detail = it },
                            onRefresh = refreshQuotes,
                            onRebalance = { showRebalanceDialog = true },
                            onSaveSnapshot = saveSnapshot,
                            onNavigate = onNavigate
                        )

                        HedgeTab.OPTIONS -> OptionsTab(
                            uiState = optionUiState,
                            dialogs = optionDialogs,
                            onOpen = { detail = it }
                        )
                    }
                }

                HedgeDetail.MAINTENANCE -> MaintenanceSection(
                    overview = overview,
                    onAddMargin = { showMarginDialog = true },
                    onRecordTransfer = { direction, amount ->
                        viewModel.loadDefaultTransferAccount { accountId ->
                            transferRequest = TransferRequest(direction, amount, accountId)
                        }
                    }
                )

                HedgeDetail.RATIO -> {
                    RatioSection(
                        overview = overview,
                        symbolConflictCount = uiState.symbolConflicts.size,
                        onAskConflicts = viewModel::askConflictsAgain
                    )
                    QuoteSection(uiState = uiState, onRefresh = refreshQuotes)
                }

                HedgeDetail.CHECKPOINT -> {
                    CheckpointSection(overview = overview)
                    HedgeHint("調整口數請先到「期貨部位」修改，再回來記錄再平衡。")
                    Button(onClick = { showRebalanceDialog = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("記錄再平衡")
                    }
                }

                HedgeDetail.RESERVE_POOL -> {
                    val pool = overview.reservePool
                    if (pool == null) {
                        HedgeSectionCard(title = "備用金池") {
                            HedgeHint("還算不出備用金池。先到右上角齒輪的「現金帳戶」勾選參與的帳戶，並輸入本週維持率。")
                        }
                    } else {
                        ReservePoolSection(
                            pool = pool,
                            rules = overview.rules,
                            referenceContractCode = overview.referenceContractCode,
                            rewardBalance = uiState.rewardBalance,
                            onOpenCashAccounts = { onNavigate(HedgeRoutes.CASH_ACCOUNTS) }
                        )
                    }
                }

                HedgeDetail.OPTION_POSITIONS,
                HedgeDetail.OPTION_BUDGET,
                HedgeDetail.OPTION_CASH,
                HedgeDetail.OPTION_DONATION -> {
                    val optionOverview = optionUiState.overview
                    when {
                        optionOverview == null -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                        current == HedgeDetail.OPTION_POSITIONS -> OptionPositionsDetail(
                            overview = optionOverview,
                            uiState = optionUiState,
                            dialogs = optionDialogs,
                            onRefreshIndex = { optionViewModel.refreshIndex() }
                        )
                        current == HedgeDetail.OPTION_BUDGET -> OptionBudgetDetail(optionOverview, optionUiState.index?.value)
                        current == HedgeDetail.OPTION_CASH -> OptionCashDetail(
                            overview = optionOverview,
                            dialogs = optionDialogs,
                            closedGrouped = optionUiState.closedGrouped,
                            onClosedGroupedChange = optionViewModel::setClosedGrouped,
                            transferGrouped = optionUiState.transferGrouped,
                            onTransferGroupedChange = optionViewModel::setTransferGrouped
                        )
                        else -> OptionDonationDetail(optionOverview, optionDialogs)
                    }
                }
            }
        }
    }

    pendingSwitch?.let { pending ->
        PresetSwitchDialog(
            pending = pending,
            onDismiss = { pendingSwitch = null },
            onConfirm = { reason ->
                pendingSwitch = null
                val onResult: (String?) -> Unit = { error ->
                    scope.launch { snackbarHostState.showSnackbar(error ?: "已切換到「${pending.presetName}」，記進決策紀錄") }
                }
                when (pending.kind) {
                    HedgeDecisionKind.RATIO -> presetViewModel.select(pending.presetId, reason, onResult)
                    HedgeDecisionKind.WITHDRAW -> withdrawPresetViewModel.select(pending.presetId, reason, onResult)
                }
            }
        )
    }

    val overview = uiState.overview
    if (showMarginDialog && overview != null) {
        MarginRecordDialog(
            today = overview.today,
            defaultOriginalMarginTotal = overview.defaultOriginalMarginTotal,
            showMarginSetupHint = overview.openValuations.isNotEmpty() && overview.defaultOriginalMarginTotal == null,
            onDismiss = { showMarginDialog = false },
            onConfirm = { date, equityText, marginText, note, onResult ->
                viewModel.addMargin(date, equityText, marginText, note) { error ->
                    onResult(error)
                    if (error == null) showMarginDialog = false
                }
            }
        )
    }

    transferRequest?.let { request ->
        if (overview != null) {
            FuturesCashTransferDialog(
                title = if (request.direction == FuturesCashTransferDirection.WITHDRAW) "記錄出金" else "記錄補回",
                accounts = uiState.transferAccounts,
                initialDate = overview.today,
                initialDirection = request.direction,
                initialAmount = request.amount,
                initialAccountId = request.accountId,
                initialNote = "",
                directionEditable = false,
                rewardPct = overview.rules.shortProfitRewardPct,
                initialShortProfit = true,
                onDismiss = { transferRequest = null },
                onConfirm = { date, direction, amountText, accountId, note, isShortProfit, onResult ->
                    viewModel.recordTransfer(date, direction, amountText, accountId, note, isShortProfit, onResult) { prefill ->
                        transferRequest = null
                        transferPrefill = prefill
                        scope.launch { snackbarHostState.showSnackbar("已記錄${direction.label}，現金帳戶也多了一筆") }
                    }
                }
            )
        }
    }

    transferPrefill?.let { prefill ->
        TransferMarginPrefillDialog(
            prefill = prefill,
            onDismiss = { transferPrefill = null },
            onConfirm = { date, equityText, marginText, note, onResult ->
                viewModel.addMargin(date, equityText, marginText, note) { error ->
                    onResult(error)
                    if (error == null) transferPrefill = null
                }
            }
        )
    }

    // 雜項 19：同一檔有多筆帶後綴的舊設定時，問要保留哪一筆（一次問一筆）
    uiState.conflictToAsk?.let { conflict ->
        SymbolConflictDialog(
            conflict = conflict,
            onLater = { viewModel.postponeConflict(conflict) },
            onKeep = { keep ->
                viewModel.resolveConflict(conflict, keep) {
                    scope.launch { snackbarHostState.showSnackbar("已保留 ${keep.symbol} 的設定，存成 ${conflict.code}") }
                }
            }
        )
    }

    if (showRebalanceDialog && overview != null) {
        RebalanceDialog(
            overview = overview,
            onDismiss = { showRebalanceDialog = false },
            onConfirm = { reason, lotsBeforeText, note, onResult ->
                viewModel.recordRebalance(reason, lotsBeforeText, note) { error ->
                    onResult(error)
                    if (error == null) {
                        showRebalanceDialog = false
                        scope.launch { snackbarHostState.showSnackbar("已記錄再平衡") }
                    }
                }
            }
        )
    }

    OptionRentDialogs(state = optionDialogs, uiState = optionUiState, viewModel = optionViewModel)
}

/** 期貨分頁：四張摘要卡、更新報價、動作，以及其他期貨相關頁面 */
@Composable
private fun ColumnScope.FuturesTab(
    overview: HedgeOverview,
    uiState: HedgeOverviewUiState,
    dividendUiState: DividendReminderUiState,
    onDismissDividend: (FuturesDividendReminder) -> Unit,
    presetUiState: HedgeRatioPresetUiState,
    onSelectPreset: (HedgeRatioPreset) -> Unit,
    withdrawPresetUiState: HedgeWithdrawPresetUiState,
    onSelectWithdrawPreset: (HedgeWithdrawPreset) -> Unit,
    onOpen: (HedgeDetail) -> Unit,
    onRefresh: () -> Unit,
    onRebalance: () -> Unit,
    onSaveSnapshot: () -> Unit,
    onNavigate: (route: String) -> Unit
) {
    // 2026-12-15：快除息、已除息待記股息；沒有提醒時不佔位置
    DividendReminderSection(uiState = dividendUiState, onDismiss = onDismissDividend)

    SummaryGrid(
        first = HedgeSummaryText.maintenance(overview) to { onOpen(HedgeDetail.MAINTENANCE) },
        second = HedgeSummaryText.ratio(overview) to { onOpen(HedgeDetail.RATIO) },
        third = HedgeSummaryText.checkpoint(overview) to { onOpen(HedgeDetail.CHECKPOINT) },
        fourth = HedgeSummaryText.reservePool(overview) to { onOpen(HedgeDetail.RESERVE_POOL) }
    )

    // 2026-12-17：空單比例預設組，看大盤情況一鍵切換三個比例
    RatioPresetSection(
        state = presetUiState.state,
        onSelect = onSelectPreset,
        onOpenDecisions = { onNavigate(HedgeRoutes.DECISIONS) }
    )

    // 2026-12-18：出金門檻預設組，例如跌多時切成出金降回 200% 多留現金
    WithdrawPresetSection(
        state = withdrawPresetUiState.state,
        onSelect = onSelectWithdrawPreset,
        onOpenDecisions = { onNavigate(HedgeRoutes.DECISIONS) }
    )

    // 原本在避險比例區塊裡的警告：摘要卡看不到，這裡提醒一行，細節點進「避險比例」
    val needsAttention = uiState.symbolConflicts.size + overview.expiredOpenPositions.size + overview.uncomputablePositions.size
    if (needsAttention > 0) {
        HedgeHint("有部位或設定需要處理，點「避險比例」看細節。", isError = true)
    }

    QuoteSection(uiState = uiState, onRefresh = onRefresh)

    HedgeSectionCard(title = "動作") {
        HedgeHint("調整口數請先到「期貨部位」修改，再回來記錄再平衡。")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onRebalance, modifier = Modifier.weight(1f)) {
                Text("記錄再平衡")
            }
            OutlinedButton(onClick = onSaveSnapshot, modifier = Modifier.weight(1f)) {
                Text("儲存本週快照")
            }
        }
    }

    NavigationList(
        listOf(
            NavigationEntry("期貨部位", "空單、多單、平倉與手動現價") { onNavigate(HedgeRoutes.FUTURES) },
            NavigationEntry("期貨出入金", "出金／補回紀錄，和現金帳戶成對") { onNavigate(HedgeRoutes.TRANSFERS) },
            NavigationEntry("下跌獲利試算", "選擇 2 買現貨／選擇 3 平倉鎖利") { onNavigate(HedgeRoutes.SIMULATION) },
            NavigationEntry("紀錄", "再平衡紀錄與週快照") { onNavigate(HedgeRoutes.HISTORY) }
        )
    )
}

/** 選擇權分頁（卡 57 選擇權收租）：四張摘要卡，以及新增價差和其他收租項目 */
@Composable
private fun ColumnScope.OptionsTab(
    uiState: OptionRentUiState,
    dialogs: OptionRentDialogState,
    onOpen: (HedgeDetail) -> Unit
) {
    val overview = uiState.overview
    if (overview == null) {
        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    SummaryGrid(
        first = HedgeSummaryText.optionPositions(overview, uiState.index?.value) to { onOpen(HedgeDetail.OPTION_POSITIONS) },
        second = HedgeSummaryText.optionBudget(overview) to { onOpen(HedgeDetail.OPTION_BUDGET) },
        third = HedgeSummaryText.optionCash(overview) to { onOpen(HedgeDetail.OPTION_CASH) },
        fourth = HedgeSummaryText.optionDonation(overview) to { onOpen(HedgeDetail.OPTION_DONATION) }
    )
    NavigationList(
        listOf(
            // 2026-12-18：風險預算、取利與資金分配、捐款和上方摘要卡重複，只留卡片當入口
            NavigationEntry("新增價差", "記錄一組新的價差單") { dialogs.adding = true }
        )
    )
}

/** 2×2 的摘要卡 */
@Composable
private fun SummaryGrid(
    first: Pair<SummaryCardText, () -> Unit>,
    second: Pair<SummaryCardText, () -> Unit>,
    third: Pair<SummaryCardText, () -> Unit>,
    fourth: Pair<SummaryCardText, () -> Unit>
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(first to second, third to fourth).forEach { (left, right) ->
            Row(
                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SummaryCard(left.first, left.second, Modifier.weight(1f).fillMaxHeight())
                SummaryCard(right.first, right.second, Modifier.weight(1f).fillMaxHeight())
            }
        }
    }
}

@Composable
private fun SummaryCard(text: SummaryCardText, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = text.label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = text.value,
                style = if (text.emphasizeSmall) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = text.tone.color()
            )
            Text(
                text = text.sub,
                style = MaterialTheme.typography.bodySmall,
                color = if (text.tone == SummaryTone.ERROR) text.tone.color() else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** 狀態色固定不跟主題換（維持率綠、比例橘、缺口紅），只有 ACCENT 用主題主色 */
@Composable
private fun SummaryTone.color(): Color = when (this) {
    SummaryTone.NORMAL -> MaterialTheme.colorScheme.onSurface
    SummaryTone.GOOD -> Color(0xFF2E7D32)
    SummaryTone.WARN -> Color(0xFFF57C00)
    SummaryTone.ERROR -> MaterialTheme.colorScheme.error
    SummaryTone.INFO -> Color(0xFF1565C0)
    SummaryTone.ACCENT -> MaterialTheme.colorScheme.primary
}

private class NavigationEntry(val title: String, val description: String, val onClick: () -> Unit)

@Composable
private fun NavigationList(entries: List<NavigationEntry>) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        Column {
            entries.forEachIndexed { index, entry ->
                if (index > 0) HorizontalDivider()
                ListItem(
                    headlineContent = { Text(entry.title) },
                    supportingContent = { Text(entry.description) },
                    trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
                    colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    modifier = Modifier.clickable(onClick = entry.onClick)
                )
            }
        }
    }
}
