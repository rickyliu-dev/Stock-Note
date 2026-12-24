package com.example.stock.feature.hedge.totalasset

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import com.example.stock.core.ui.component.SelectChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.asset.AssetChartMode
import com.example.stock.core.domain.model.AssetHistoryRange
import com.example.stock.core.domain.totalasset.DebtRecalculation
import com.example.stock.core.domain.totalasset.TotalAssetChartValue
import com.example.stock.core.domain.totalasset.TotalAssetRange
import com.example.stock.core.domain.totalasset.TotalAssetSnapshot
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeSectionCard
import com.example.stock.feature.home.component.AssetLineChartPage
import java.util.Locale
import kotlinx.datetime.LocalDate

private val UpColor = Color(0xFFE53935)
private val DownColor = Color(0xFF43A047)

/**
 * 資產頁的「整體資產」分頁內容（2026-12-18，只有 Pro）：期貨權益數＋現金＋選的帳戶股票現值，
 * 看區間第一天到最後一天的漲跌 %，和首頁各帳戶的資產走勢分開。外框（標題、分頁）在 AssetScreen。
 * 也顯示質押和貸款的負債與淨值，圖可以切換畫資產或淨值。
 *
 * @param onManageDebts 「管理質押和貸款」：切到「負債」分頁
 */
@Composable
fun TotalAssetContent(
    padding: PaddingValues,
    onManageDebts: () -> Unit,
    viewModel: TotalAssetViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // 2026-12-22：手動紀錄的對話框；editingManualDate 是修改中那筆的日期，addingManual 是新增
    var showingHistory by rememberSaveable { mutableStateOf(false) }
    var addingManual by rememberSaveable { mutableStateOf(false) }
    var editingManualDate by rememberSaveable { mutableStateOf<String?>(null) }
    var recalculatingDebt by rememberSaveable { mutableStateOf(false) }

    if (!uiState.isLoaded) {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LatestSection(
            latest = uiState.latest,
            hasDebtRecords = uiState.hasDebtRecords,
            onManageDebts = onManageDebts
        )
        val currentDay = uiState.today
        val firstDay = uiState.firstRecordedDate
        if (currentDay != null && firstDay != null) {
            OtherAssetSection(
                assets = uiState.otherAssets,
                today = currentDay,
                defaultStartDate = firstDay,
                onSave = viewModel::saveOtherAsset,
                onDelete = viewModel::deleteOtherAsset
            )
        }
        NetWorthGoalSection(
            goal = uiState.netWorthGoal,
            progress = uiState.goalProgress,
            onSave = viewModel::saveNetWorthGoal
        )
        ChartSection(
            uiState = uiState,
            onRangeSelected = viewModel::selectRange,
            onValueSelected = viewModel::selectChartValue,
            onFlowAdjustedChange = viewModel::setFlowAdjusted,
            onAddManual = { addingManual = true },
            onShowHistory = { showingHistory = true }
        )
        MultiAccountTrendSection(
            uiState = uiState,
            onShowChange = viewModel::setShowMultiAccountTrend,
            onRangeSelected = viewModel::selectMultiTrendRange,
            onModeSelected = viewModel::selectMultiTrendMode
        )
        AccountsSection(
            uiState = uiState,
            onCheckedChange = viewModel::setAccountChecked,
            onFollowAll = viewModel::followAllAccounts
        )
        HedgeHint(
            "每天打開首頁更新報價、或打開這頁時存一筆，同一天只留最後一筆；期貨權益不回補，從開始用這頁那天算起。" +
                (if (uiState.flowAdjusted) "" else "沒扣掉出入金時，轉薪水等入金進選的帳戶也會算成上漲；") +
                "改帳戶選擇只影響今天以後的點（扣掉出入金用的是現在勾選的帳戶）。" +
                "區間漲跌右上「＋」可以自己記一筆（補以前的也可以），時鐘看過去紀錄。"
        )
    }

    val today = uiState.today
    val manualDates = uiState.history.filter { it.manual }.map { it.date }.toSet()
    val recalculationStart = today?.let { DebtRecalculation.defaultStart(uiState.recordedDates, it) }
    if (showingHistory) {
        TotalAssetHistoryDialog(
            history = uiState.history,
            recordedDates = uiState.recordedDates,
            filter = uiState.historyFilter,
            onFilterSelected = viewModel::selectHistoryFilter,
            onEdit = { editingManualDate = it.date.toString() },
            onDelete = viewModel::deleteManualEntry,
            onAdd = { addingManual = true },
            onRecalculateDebt = { recalculatingDebt = true }.takeIf { recalculationStart != null },
            onDismiss = { showingHistory = false }
        )
    }
    if (recalculatingDebt && today != null && recalculationStart != null) {
        DebtRecalculationDialog(
            recorded = uiState.recorded,
            manualDates = manualDates,
            debtRecords = uiState.debtRecords,
            defaultStart = recalculationStart,
            today = today,
            onDismiss = { recalculatingDebt = false },
            onConfirm = viewModel::recalculateDebts
        )
    }
    val editingManual = uiState.history.firstOrNull { it.manual && it.date.toString() == editingManualDate }
    if (today != null && (addingManual || editingManual != null)) {
        ManualTotalAssetDialog(
            today = today,
            editing = editingManual,
            manualDates = manualDates,
            recordedDates = uiState.recordedDates,
            debtRecords = uiState.debtRecords,
            onDismiss = {
                addingManual = false
                editingManualDate = null
            },
            onConfirm = viewModel::saveManualEntry
        )
    }
}

@Composable
private fun LatestSection(latest: TotalAssetSnapshot?, hasDebtRecords: Boolean, onManageDebts: () -> Unit) {
    HedgeSectionCard(title = "今天") {
        if (latest == null) {
            HedgeHint("還沒有紀錄。")
            TextButton(onClick = onManageDebts) { Text("管理質押和貸款") }
            return@HedgeSectionCard
        }
        HedgeLabelValue("期貨權益總值", HedgeFormat.money(latest.futuresEquity))
        if (!latest.hasFuturesEquity) {
            HedgeHint("還沒有輸入過權益總值，期貨先算 0。到避險頁的維持率輸入一次就會算進來。", isError = true)
        }
        HedgeLabelValue("現金", HedgeFormat.money(latest.cash))
        HedgeLabelValue("股票現值", HedgeFormat.money(latest.stockValue))
        if (latest.otherAssets != 0L) HedgeLabelValue("其他資產", HedgeFormat.money(latest.otherAssets))
        HedgeLabelValue("資產合計", HedgeFormat.money(latest.total), emphasized = true)
        HedgeLabelValue("負債（質押＋貸款）", HedgeFormat.money(-(latest.debt ?: 0L)))
        HedgeLabelValue("淨值", HedgeFormat.money(latest.net), emphasized = true)
        if (!hasDebtRecords) HedgeHint("還沒有質押或貸款紀錄，淨值和資產合計一樣。")
        HedgeHint("${latest.date} 存的；期貨權益總值用避險頁的估算權益總值，估算不出來時用最後一次輸入的。")
        TextButton(onClick = onManageDebts) { Text("管理質押和貸款") }
    }
}

@Composable
private fun ChartSection(
    uiState: TotalAssetUiState,
    onRangeSelected: (TotalAssetRange) -> Unit,
    onValueSelected: (TotalAssetChartValue) -> Unit,
    onFlowAdjustedChange: (Boolean) -> Unit,
    onAddManual: () -> Unit,
    onShowHistory: () -> Unit
) {
    HedgeSectionCard(
        title = "區間漲跌",
        actions = {
            // 2026-12-22：「＋」自己記一筆（可以補以前的），時鐘看過去紀錄
            IconButton(onClick = onAddManual) {
                Icon(Icons.Default.Add, contentDescription = "記一筆整體資產")
            }
            IconButton(onClick = onShowHistory) {
                Icon(Icons.Default.History, contentDescription = "過去紀錄")
            }
        }
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TotalAssetChartValue.entries.forEach { value ->
                SelectChip(
                    selected = uiState.chartValue == value,
                    onClick = { onValueSelected(value) },
                    label = { Text(value.label) }
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TotalAssetRange.entries.forEach { range ->
                SelectChip(
                    selected = uiState.range == range,
                    onClick = { onRangeSelected(range) },
                    label = { Text(range.label) }
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectChip(
                selected = uiState.flowAdjusted,
                onClick = { onFlowAdjustedChange(!uiState.flowAdjusted) },
                label = { Text("扣掉出入金") }
            )
        }
        val change = uiState.periodChange
        val adjusted = uiState.adjustedChange
        if (uiState.flowAdjusted && adjusted != null) {
            val percentText = adjusted.percent?.let { " (${signedPercent(it)})" } ?: ""
            PeriodChangeRow(adjusted.startDate, adjusted.endDate, adjusted.gain, percentText)
            if (change != null) HedgeLabelValue("帳面變化", HedgeFormat.signedMoney(change.change))
            HedgeLabelValue("期間出入金（放進 +、拿出 −）", HedgeFormat.signedMoney(adjusted.flows))
            if (uiState.chartValue == TotalAssetChartValue.NET && adjusted.debtChange != 0L) {
                HedgeLabelValue("期間借款 +／還款 −", HedgeFormat.signedMoney(adjusted.debtChange))
            }
        } else if (change != null) {
            val percentText = change.percent?.let { " (${signedPercent(it)})" } ?: ""
            PeriodChangeRow(change.startDate, change.endDate, change.change, percentText)
        }
        val removed = if (uiState.flowAdjusted && adjusted != null) adjusted.removed else change?.removed ?: 0L
        if (removed != 0L) HedgeHint("期間刪掉的其他資產 ${HedgeFormat.money(removed)} 不算虧損，已經從漲跌裡排除。")
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (uiState.points.size < 2) {
                Text(
                    text = "每天會存一筆整體資產\n累積兩天以上就會畫出走勢\n也可以按右上「＋」補以前的紀錄",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            } else {
                TotalAssetLineChart(
                    points = uiState.points,
                    percents = uiState.percents,
                    amounts = uiState.comparableAmounts,
                    value = uiState.chartValue,
                    flowAdjusted = uiState.flowAdjusted
                )
            }
        }
        HedgeHint(
            if (uiState.flowAdjusted) {
                "扣掉出入金：每兩天之間的漲跌先扣掉那段的入金、出金，剩下的才算賺賠，再一段段連乘成報酬 %（時間加權）。" +
                    "轉薪水進來不算上漲，本金變大也不會把 % 稀釋。這條線是報酬，所以左邊標 %，關掉才標金額。出入金算：選的帳戶的入金、出金、調整的差額、" +
                    "沒開現金管理帳戶的買賣和股息、期貨出入金、其他資產開始算或改成 0 的金額（勾了「這是現金」的每次增減都算）；帳戶之間互轉兩邊抵掉。" +
                    "淨值模式另外把借款、還款也當出入金，% 用淨值當分母，看自己的錢的報酬。點一下或按住拖動看每天的數字。" +
                    (if (uiState.points.any { it.manual }) "手動記的點前後那段不扣出入金：資產模式那段入金會算成上漲，淨值模式看淨值變化。" else "")
            } else {
                "左邊是${uiState.chartValue.label}金額，虛線是區間第一天，看往上或往下多少，入金也會算成上漲。點一下或按住拖動看每天的數字。" +
                    "淨值 = 資產合計 − 質押和貸款；用質押借錢買股票時，資產會變多，淨值不會。"
            }
        )
    }
}

/** 區間日期和漲跌（2026-12-24）：金額和 % 一定在同一行靠右，金額很大放不下時換行的是日期 */
@Composable
private fun PeriodChangeRow(start: LocalDate, end: LocalDate, change: Long, percentText: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$start ~ $end",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = HedgeFormat.signedMoney(change) + percentText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (change >= 0) UpColor else DownColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * 多帳戶走勢（2026-12-18）：勾選帳戶首頁的資產走勢（股票＋現金，不含期貨和負債）每天加起來，
 * 用的是各帳戶已經存好的每日紀錄，所以有以前的歷史；圖和首頁的資產走勢一樣（總資產／累積損益）。
 * 可以關掉，關掉時只留開關。
 */
@Composable
private fun MultiAccountTrendSection(
    uiState: TotalAssetUiState,
    onShowChange: (Boolean) -> Unit,
    onRangeSelected: (AssetHistoryRange) -> Unit,
    onModeSelected: (AssetChartMode) -> Unit
) {
    HedgeSectionCard(title = "多帳戶走勢") {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("顯示多帳戶走勢", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Switch(checked = uiState.showMultiAccountTrend, onCheckedChange = onShowChange)
        }
        if (!uiState.showMultiAccountTrend) return@HedgeSectionCard
        // 首頁的資產走勢圖本身就有區間、模式和「不到兩天」的提示
        Box(modifier = Modifier.fillMaxWidth().height(320.dp)) {
            AssetLineChartPage(
                historyData = uiState.multiTrendPoints,
                selectedRange = uiState.multiTrendRange,
                onRangeSelected = onRangeSelected,
                mode = uiState.multiTrendMode,
                onModeSelected = onModeSelected
            )
        }
        HedgeHint(
            "把下面勾選帳戶在首頁的資產走勢（股票＋現金，不含期貨和負債）每天加起來，有以前的紀錄。" +
                "累積損益模式的 % 和首頁一樣扣掉出入金（時間加權）。某帳戶那天沒紀錄時用它前一天的值，還沒開始的帳戶算 0。"
        )
    }
}

@Composable
private fun AccountsSection(
    uiState: TotalAssetUiState,
    onCheckedChange: (Long, Boolean) -> Unit,
    onFollowAll: () -> Unit
) {
    HedgeSectionCard(title = "算哪些帳戶") {
        if (uiState.accounts.isEmpty()) {
            HedgeHint("目前沒有新台幣帳戶。")
            return@HedgeSectionCard
        }
        HedgeHint(
            if (uiState.followsAllAccounts) {
                "目前算全部新台幣帳戶（之後新增的帳戶也會自動算進來）。可以多選，勾掉不想算的。"
            } else {
                "只算勾選的帳戶，可以多選。沒有匯率資料，所以外幣帳戶不能選。"
            }
        )
        uiState.accounts.forEach { row ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = row.checked, onCheckedChange = { onCheckedChange(row.accountId, it) })
                Column(modifier = Modifier.weight(1f)) {
                    Text(row.name, style = MaterialTheme.typography.bodyLarge)
                    if (!row.hasCash) HedgeHint("沒開現金管理，只算股票")
                }
            }
        }
        if (!uiState.followsAllAccounts) {
            TextButton(onClick = onFollowAll) { Text("改回全部帳戶") }
        }
    }
}

internal fun signedPercent(value: Double): String =
    (if (value >= 0) "+" else "") + String.format(Locale.US, "%.2f", value) + "%"
