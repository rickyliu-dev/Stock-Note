package com.example.stock.feature.hedge.overview

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import com.example.stock.core.domain.hedge.model.CheckpointReset
import com.example.stock.core.domain.hedge.model.CheckpointStatus
import com.example.stock.core.domain.hedge.model.HedgeBandStatus
import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.MarginPrefill
import com.example.stock.core.domain.hedge.model.MaintenanceAction
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeRoutes
import com.example.stock.feature.hedge.common.HedgeScaffold
import com.example.stock.feature.hedge.common.HedgeSectionCard
import com.example.stock.feature.hedge.history.label
import com.example.stock.feature.hedge.margin.MarginRecordDialog
import com.example.stock.feature.hedge.margin.color
import com.example.stock.feature.hedge.margin.label
import com.example.stock.feature.hedge.margin.ratioText
import com.example.stock.feature.hedge.transfers.FuturesCashTransferDialog
import com.example.stock.feature.hedge.transfers.TransferMarginPrefillDialog
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime

/**
 * 週檢視頁（避險功能架構 8.1），避險功能的主畫面。定位是「每週開一次」：
 * 由上到下是維持率、檢查點、避險比例、動作，最後是連到其他頁的項目。
 *
 * App 只做紀錄與判斷：未到檢查點時不顯示建議口數，避免看到數字就想動。
 */
@Composable
fun HedgeOverviewScreen(
    onBack: () -> Unit,
    onNavigate: (route: String) -> Unit,
    viewModel: HedgeOverviewViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // 雜項 24 第二段：看得到這頁的時候，期貨交易時段每 1 分鐘更新即時價；離開或切到背景就停止
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, viewModel) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.pollFuturesIntraday() }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showMarginDialog by remember { mutableStateOf(false) }
    var showRebalanceDialog by remember { mutableStateOf(false) }
    // 卡 56：從參考動作記錄出入金
    var transferRequest by remember { mutableStateOf<TransferRequest?>(null) }
    var transferPrefill by remember { mutableStateOf<MarginPrefill?>(null) }

    HedgeScaffold(title = "避險", onBack = onBack, snackbarHostState = snackbarHostState) { padding ->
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
            MaintenanceSection(
                overview = overview,
                onAddMargin = { showMarginDialog = true },
                onRecordTransfer = { direction, amount ->
                    viewModel.loadDefaultTransferAccount { accountId ->
                        transferRequest = TransferRequest(direction, amount, accountId)
                    }
                }
            )
            CheckpointSection(overview = overview)
            QuoteSection(
                uiState = uiState,
                onRefresh = {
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
            )
            RatioSection(
                overview = overview,
                symbolConflictCount = uiState.symbolConflicts.size,
                onAskConflicts = viewModel::askConflictsAgain
            )
            overview.reservePool?.let { pool ->
                ReservePoolSection(pool = pool, rules = overview.rules, referenceContractCode = overview.referenceContractCode, rewardBalance = uiState.rewardBalance, onOpenCashAccounts = { onNavigate(HedgeRoutes.CASH_ACCOUNTS) })
            }

            HedgeSectionCard(title = "動作") {
                HedgeHint("調整口數請先到「期貨部位」修改，再回來記錄再平衡。")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { showRebalanceDialog = true }, modifier = Modifier.weight(1f)) {
                        Text("記錄再平衡")
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.saveSnapshot { date ->
                                scope.launch { snackbarHostState.showSnackbar("已儲存 $date 的快照") }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("儲存本週快照")
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column {
                    NavigationItem("避險標的", "勾選計入避險的現貨與權重") { onNavigate(HedgeRoutes.SYMBOLS) }
                    HorizontalDivider()
                    NavigationItem("期貨部位", "空單、多單、平倉與手動現價") { onNavigate(HedgeRoutes.FUTURES) }
                    HorizontalDivider()
                    NavigationItem("現金帳戶", "勾選參與避險備用金池的現金帳戶") { onNavigate(HedgeRoutes.CASH_ACCOUNTS) }
                    HorizontalDivider()
                    NavigationItem("期貨出入金", "出金／補回紀錄，和現金帳戶成對") { onNavigate(HedgeRoutes.TRANSFERS) }
                    HorizontalDivider()
                    NavigationItem("選擇權收租", "價差紀錄、風險預算與組數試算、取利與資金分配") { onNavigate(HedgeRoutes.OPTIONS) }
                    HorizontalDivider()
                    NavigationItem("下跌獲利試算", "選擇 2 買現貨／選擇 3 平倉鎖利") { onNavigate(HedgeRoutes.SIMULATION) }
                    HorizontalDivider()
                    NavigationItem("紀錄", "再平衡紀錄與週快照") { onNavigate(HedgeRoutes.HISTORY) }
                    HorizontalDivider()
                    NavigationItem("規則參數", "區間、目標、觸發幅度、維持率門檻") { onNavigate(HedgeRoutes.RULES) }
                    HorizontalDivider()
                    NavigationItem("契約設定", "契約乘數與每口原始保證金") { onNavigate(HedgeRoutes.CONTRACTS) }
                }
            }
        }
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
}

/** 1. 維持率：最新一筆的維持率、狀態、可出金金額、輸入日期 */
@Composable
private fun MaintenanceSection(
    overview: HedgeOverview,
    onAddMargin: () -> Unit,
    onRecordTransfer: (FuturesCashTransferDirection, Long) -> Unit
) {
    HedgeSectionCard(title = "維持率") {
        val record = overview.latestMargin
        val maintenance = overview.maintenance
        if (record == null || maintenance == null) {
            HedgeHint("尚未輸入。每週輸入一次期貨帳戶的權益數與原始保證金合計。")
        } else {
            val action = overview.maintenanceAction
            HedgeLabelValue(
                label = "維持率",
                value = maintenance.ratioText(),
                valueColor = action.color(),
                emphasized = true
            )
            // 卡 54：狀態照出金門檻／下限分三段；可出金金額只在 ≥ 出金門檻時顯示
            HedgeLabelValue("狀態", action.label(overview.rules), valueColor = action.color())
            if (action is MaintenanceAction.Withdraw) {
                HedgeLabelValue("可出金金額", HedgeFormat.money(action.amount))
            }
            action?.let { MaintenanceActionLines(it, overview, onRecordTransfer) }
            HedgeLabelValue("權益數／原始保證金", "${HedgeFormat.money(record.equity)}／${HedgeFormat.money(record.originalMarginTotal)}")
            val daysAgo = daysBetween(record.date, overview)
            HedgeHint("輸入日期 ${record.date}" + if (daysAgo > 0) "（$daysAgo 天前）" else "（今天）")
        }
        OutlinedButton(onClick = onAddMargin, modifier = Modifier.fillMaxWidth()) {
            Text("輸入本週維持率")
        }
    }
}

/** 維持率的參考動作（卡 54，資金規則 v1.0）：只給參考數字，做不做由使用者決定 */
@Composable
private fun MaintenanceActionLines(
    action: MaintenanceAction,
    overview: HedgeOverview,
    onRecordTransfer: (FuturesCashTransferDirection, Long) -> Unit
) {
    val rules = overview.rules
    val text = when (action) {
        is MaintenanceAction.Withdraw -> {
            val buyable = overview.reservePool?.buyable ?: 0L
            "出金 ${HedgeFormat.money(action.amount)} 降回 ${rules.maintenanceBasePct}%，錢回現金帳戶；" +
                if (buyable > 0L) {
                    "可買現貨約 ${HedgeFormat.money(buyable)}，照目標權重買（見備用金池）"
                } else {
                    "總池低於目標，出金後先留在現金帳戶"
                }
        }

        MaintenanceAction.Hold -> "不動"

        is MaintenanceAction.TopUp -> {
            val sell = if (action.toSell > 0L) "再賣 ${rules.sellSymbol} 約 ${HedgeFormat.money(action.toSell)}" else ""
            if (action.fromCash > 0L) {
                "從現金帳戶轉入 ${HedgeFormat.money(action.fromCash)} 補回 ${rules.maintenanceBasePct}%" +
                    if (sell.isNotEmpty()) "；現金不夠，$sell" else ""
            } else {
                "補回 ${rules.maintenanceBasePct}% 需 ${HedgeFormat.money(action.required)}；現金帳戶沒有現金，$sell"
            }
        }
    }
    Text("參考動作：$text")
    if (action is MaintenanceAction.TopUp && action.overCap > 0L) {
        HedgeHint(
            "超過單次賣出上限 ${HedgeFormat.money(action.sellCap)}（多 ${HedgeFormat.money(action.overCap)}），做不做自己決定。",
            isError = true
        )
    }
    // 卡 56：做了之後在這裡記錄，現金帳戶那筆一起寫
    when {
        action is MaintenanceAction.Withdraw && action.amount > 0L ->
            OutlinedButton(onClick = { onRecordTransfer(FuturesCashTransferDirection.WITHDRAW, action.amount) }) {
                Text("記錄出金")
            }

        action is MaintenanceAction.TopUp && action.fromCash > 0L ->
            OutlinedButton(onClick = { onRecordTransfer(FuturesCashTransferDirection.DEPOSIT, action.fromCash) }) {
                Text("記錄補回")
            }
    }
}

/** 卡 56：從參考動作記錄出入金時帶入的方向、金額、帳戶 */
private data class TransferRequest(
    val direction: FuturesCashTransferDirection,
    val amount: Long,
    val accountId: Long?
)

/** 2. 檢查點：加權市值較上次再平衡的變動、下次結算日、狀態 */
@Composable
private fun CheckpointSection(overview: HedgeOverview) {
    val checkpoint = overview.checkpoint
    val rules = overview.rules
    HedgeSectionCard(title = "檢查點") {
        when (val status = checkpoint.status) {
            CheckpointStatus.NoBaseline -> {
                Text("尚未建立基準", fontWeight = FontWeight.Bold)
                HedgeHint("先記錄一次再平衡，建立基準。之後的市值變動會從那個基礎起算。")
            }

            CheckpointStatus.NotReached -> {
                Text("未到檢查點", fontWeight = FontWeight.Bold)
                if (checkpoint.settlementHandled) {
                    HedgeHint("本結算週已記錄過再平衡，不再因結算提醒。")
                }
            }

            is CheckpointStatus.Reached -> {
                Text(
                    text = "已到檢查點（${status.reason.label()}）",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (checkpoint.valueMoveReached && checkpoint.settlementReached) {
                    HedgeHint("市值變動與結算兩個條件同時成立。")
                }
            }
        }

        overview.checkpointReset?.let { CheckpointResetLines(it, rules) }

        val trigger = HedgeFormat.bp(rules.rebalanceTriggerBp)
        val baseChange = checkpoint.baseChange
        if (baseChange != null) {
            HedgeLabelValue("加權市值較上次再平衡", "${HedgeFormat.signedPercent(baseChange)}（達 ±$trigger 觸發）")
        }
        overview.latestRebalance?.let { last ->
            HedgeLabelValue("上次再平衡", "${last.date}　基礎 ${HedgeFormat.money(last.weightedBaseValue)}")
        }

        val settlementDate = checkpoint.nextSettlementDate
        val days = checkpoint.daysToSettlement
        if (settlementDate != null && days != null) {
            HedgeLabelValue(
                "下次結算日（預估）",
                "$settlementDate　" + if (days == 0) "今天" else "剩 $days 天"
            )
        } else {
            HedgeLabelValue("下次結算日", "沒有未平倉的契約")
        }
    }
}

/** 檢查點的增加金額與建議賣出（卡 55，資金規則 v1.0）：只在到檢查點時顯示，只是參考 */
@Composable
private fun CheckpointResetLines(reset: CheckpointReset, rules: HedgeRules) {
    HorizontalDivider()
    Text("增加金額與建議賣出", fontWeight = FontWeight.Bold)
    if (!reset.hasBaseline) {
        HedgeHint("上次再平衡紀錄沒有實際市值。先記錄一次再平衡（口數不變也可以），當作實際市值的起點。")
        HedgeLabelValue("現在實際市值", HedgeFormat.money(reset.actualMarketValue))
        return
    }
    HedgeLabelValue("上次實際市值", HedgeFormat.money(reset.lastActualMarketValue ?: 0L))
    HedgeLabelValue("現在實際市值", HedgeFormat.money(reset.actualMarketValue))
    HedgeLabelValue("期間買進／賣出", "${HedgeFormat.money(reset.period.bought)}／${HedgeFormat.money(reset.period.sold)}")
    val increase = reset.increase ?: 0L
    HedgeLabelValue("增加金額", HedgeFormat.signedMoney(increase), emphasized = true)
    if (increase <= 0L) {
        Text("參考：沒有增加，不賣。")
        return
    }
    val targetText = if (reset.reachedTarget) "已達目標" else "未達目標"
    HedgeLabelValue("建議賣出", "${HedgeFormat.money(reset.suggestedSell)}（$targetText ${HedgeFormat.bp(reset.sellBp)}）")
    if (reset.deferred > 0L) {
        HedgeLabelValue("本次可賣", HedgeFormat.money(reset.sellNow))
        HedgeHint(
            "超過單次賣出上限（${rules.sellSymbol} 持股 ${HedgeFormat.bp(rules.sellCapBp)}，${HedgeFormat.money(reset.sellCap)}），" +
                "其餘 ${HedgeFormat.money(reset.deferred)} 下個檢查點再賣。"
        )
    }
    val topUp = reset.topUpFutures
    val toCash = reset.toCash
    when {
        topUp != null && toCash != null -> {
            HedgeLabelValue("先補期貨（回到 ${rules.maintenanceBasePct}%）", HedgeFormat.money(topUp))
            HedgeLabelValue("回到現金帳戶", HedgeFormat.money(toCash))
        }
        reset.isMarginPerLotMissing -> HedgeHint("契約設定缺原始保證金，算不出先補期貨多少。", isError = true)
        else -> HedgeHint("尚未輸入維持率，算不出先補期貨多少。")
    }
}

/**
 * 報價（雜項 9）：首頁只更新目前帳戶的報價，這裡一次更新所有帳戶持股與 0050。
 * 不自動更新，維持「每週開一次、手動更新」。
 */
@Composable
private fun QuoteSection(uiState: HedgeOverviewUiState, onRefresh: () -> Unit) {
    HedgeSectionCard(title = "報價") {
        val refreshedAt = uiState.lastQuotesRefreshedAt
        if (refreshedAt == null) {
            HedgeHint("這次開啟 App 後還沒在這裡更新過。首頁的更新只包含目前帳戶，其他帳戶與 0050 的報價可能是舊的。")
        } else {
            val time = refreshedAt.toLocalDateTime(TimeZone.currentSystemDefault())
            HedgeLabelValue(
                "上次更新",
                "${time.date} ${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}"
            )
        }
        uiState.futuresQuoteError?.let { HedgeHint(it, isError = true) }
        uiState.futuresIntradayNotice?.let { HedgeHint(it) }
        if (uiState.failedQuoteSymbols.isNotEmpty()) {
            HedgeHint(
                "抓不到報價：${uiState.failedQuoteSymbols.joinToString("、")}。這些代號仍用舊報價（沒報價過的用平均成本）。",
                isError = true
            )
        }
        OutlinedButton(
            onClick = onRefresh,
            enabled = !uiState.isRefreshingQuotes,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (uiState.isRefreshingQuotes) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("  更新中…")
            } else {
                Text("更新所有帳戶的報價與期貨價格")
            }
        }
        HedgeHint("期貨價格：交易時段（日盤、夜盤）每分鐘自動更新即時價，收盤後用當天結算價；打開這頁或首頁更新時也會一起更新，原始保證金每小時最多更新一次。資料來源：臺灣期貨交易所")
    }
}

/** 3. 避險比例：避險基礎、淨空單名目、比例、區間狀態，以及（到檢查點時）建議口數 */
@Composable
private fun RatioSection(overview: HedgeOverview, symbolConflictCount: Int, onAskConflicts: () -> Unit) {
    val rules = overview.rules
    val ratio = overview.ratio
    HedgeSectionCard(title = "避險比例") {
        if (symbolConflictCount > 0) {
            // 雜項 19：還原舊備份留下的 .TW／.TWO 兩筆設定，選好之前那檔不計入避險基礎
            HedgeHint("有 $symbolConflictCount 檔舊的避險設定待確認，確認前不計入避險基礎，比例可能偏高。", isError = true)
            TextButton(onClick = onAskConflicts) { Text("現在確認") }
        }
        if (overview.expiredOpenPositions.isNotEmpty()) {
            // 雜項 21：只提示，名目與比例照樣計入
            HedgeHint(
                "有 ${overview.expiredOpenPositions.size} 筆部位已過結算日（預估）仍未平倉：" +
                    overview.expiredOpenPositions.joinToString("、") {
                        "${it.contractCode} ${HedgeFormat.contractMonth(it.contractMonth)}"
                    } +
                    "。比例仍計入這些部位，請到「期貨部位」記錄平倉。",
                isError = true
            )
        }
        HedgeLabelValue("避險基礎", HedgeFormat.money(overview.baseValue))
        HedgeLabelValue(
            "淨空單名目",
            if (overview.notional.grossLong > 0L) {
                "${HedgeFormat.money(overview.notional.net)}（空 ${HedgeFormat.money(overview.notional.grossShort)} − 多 ${HedgeFormat.money(overview.notional.grossLong)}）"
            } else {
                HedgeFormat.money(overview.notional.net)
            }
        )
        HedgeLabelValue("淨空單口數", HedgeLotsText.netShortLots(overview))
        // 雜項 20：別的契約的多單不減口數，另外列出；名目已算進上面的淨空單名目
        overview.unmatchedLongs.forEach { long ->
            HedgeLabelValue("另有多單", HedgeLotsText.unmatchedLong(long))
        }
        HedgeLabelValue(
            label = "比例",
            value = ratio.ratio?.let { HedgeFormat.percent(it) } ?: "—",
            valueColor = bandColor(ratio.status),
            emphasized = true
        )
        HedgeLabelValue("狀態", bandLabel(ratio.status), valueColor = bandColor(ratio.status))
        HedgeLabelValue("區間", bandRangeText(rules))

        if (overview.hasPositionWithoutPrice) {
            HedgeHint("部分部位無現價，暫時用進場價計算名目。可到「期貨部位」輸入手動現價。")
        }
        if (overview.uncomputablePositions.isNotEmpty()) {
            HedgeHint(
                "有 ${overview.uncomputablePositions.size} 筆部位找不到契約設定，無法計算，沒有計入名目。請到「契約設定」或「期貨部位」處理。",
                isError = true
            )
        }

        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
        AdviceText(overview)
    }
}

/**
 * 行動建議。只有到檢查點才顯示建議口數；檢查點之間只寫「不動作」（架構的設計原則 4）。
 */
@Composable
private fun AdviceText(overview: HedgeOverview) {
    val status = overview.ratio.status

    when {
        status == HedgeBandStatus.NO_BASE -> HedgeHint("沒有勾選任何避險標的。到「避險標的」勾選後才會有避險基礎與比例。")

        overview.checkpoint.status == CheckpointStatus.NoBaseline ->
            HedgeHint("尚未建立基準，不提供建議口數。")

        overview.checkpoint.status == CheckpointStatus.NotReached ->
            Text("未到檢查點，不動作。", fontWeight = FontWeight.Bold)

        status == HedgeBandStatus.IN_BAND -> Text("區間內，不用調整。", fontWeight = FontWeight.Bold)

        // 雜項 23：只列調整後落在區間內的組合，依總口數由少到多，最多 3 個
        overview.combos.isNotEmpty() -> {
            Text("候選組合（依總口數由少到多）", fontWeight = FontWeight.Bold)
            overview.combos.forEachIndexed { index, combo ->
                Text(
                    text = "${index + 1}. ${HedgeComboText.title(combo)}",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                HedgeHint(HedgeComboText.detail(combo))
            }
            HedgeHint(HedgeComboText.prices(overview.comboContracts))
        }

        overview.comboContracts.isEmpty() -> HedgeHint(
            "到檢查點且在區間外，但沒有任何契約的價格可以計算每口名目，不提供建議。" +
                "請按「更新所有帳戶的報價與期貨價格」，或到「期貨部位」輸入手動現價。"
        )

        // 每種組合都會跨過區間：一口切太大，這次不用動作
        else -> {
            Text("沒有能落進區間的調整組合，這次不用動作。", fontWeight = FontWeight.Bold)
            HedgeHint(HedgeComboText.prices(overview.comboContracts))
        }
    }
}

@Composable
private fun NavigationItem(title: String, description: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(description) },
        trailingContent = {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        },
        modifier = Modifier.clickable(onClick = onClick)
    )
}

private fun bandLabel(status: HedgeBandStatus): String = when (status) {
    HedgeBandStatus.NO_BASE -> "沒有勾選任何避險標的"
    HedgeBandStatus.NO_SHORT -> "無空單（比例 0%）"
    HedgeBandStatus.BELOW -> "低於區間"
    HedgeBandStatus.IN_BAND -> "區間內"
    HedgeBandStatus.ABOVE -> "高於區間"
}

@Composable
private fun bandColor(status: HedgeBandStatus): Color = when (status) {
    HedgeBandStatus.IN_BAND -> Color(0xFF2E7D32)
    HedgeBandStatus.BELOW, HedgeBandStatus.ABOVE, HedgeBandStatus.NO_SHORT -> Color(0xFFF57C00)
    HedgeBandStatus.NO_BASE -> Color.Unspecified
}

private fun bandRangeText(rules: HedgeRules): String =
    "${HedgeFormat.bp(rules.lowerBandBp)}–${HedgeFormat.bp(rules.upperBandBp)}（目標 ${HedgeFormat.bp(rules.targetBp)}）"

/** 某個日期距離今天幾天（未來的日期當作 0） */
private fun daysBetween(date: LocalDate, overview: HedgeOverview): Int =
    maxOf(0, date.daysUntil(overview.today))
