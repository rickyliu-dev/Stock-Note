package com.example.stock.feature.hedge.totalasset

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.asset.AssetChartMode
import com.example.stock.core.domain.model.AssetHistoryRange
import com.example.stock.core.domain.totalasset.TotalAssetChartCalculator
import com.example.stock.core.domain.totalasset.TotalAssetChartValue
import com.example.stock.core.domain.totalasset.TotalAssetRange
import com.example.stock.core.domain.totalasset.TotalAssetSnapshot
import com.example.stock.core.ui.theme.themedColor
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeSectionCard
import com.example.stock.feature.home.component.AssetLineChartPage
import java.util.Locale
import kotlinx.datetime.LocalDate

private val UpColor = Color(0xFFE53935)
private val DownColor = Color(0xFF43A047)
/** 折線的顏色：跟主題，紫（原本）維持藍色 */
private val OriginalLineColor = Color(0xFF2196F3)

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

    if (showingHistory) {
        TotalAssetHistoryDialog(
            history = uiState.history,
            recordedDates = uiState.recordedDates,
            filter = uiState.historyFilter,
            onFilterSelected = viewModel::selectHistoryFilter,
            onEdit = { editingManualDate = it.date.toString() },
            onDelete = viewModel::deleteManualEntry,
            onAdd = { addingManual = true },
            onDismiss = { showingHistory = false }
        )
    }
    val today = uiState.today
    val editingManual = uiState.history.firstOrNull { it.manual && it.date.toString() == editingManualDate }
    if (today != null && (addingManual || editingManual != null)) {
        ManualTotalAssetDialog(
            today = today,
            editing = editingManual,
            manualDates = uiState.history.filter { it.manual }.map { it.date }.toSet(),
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
                    value = uiState.chartValue
                )
            }
        }
        HedgeHint(
            if (uiState.flowAdjusted) {
                "扣掉出入金：每兩天之間的漲跌先扣掉那段的入金、出金，剩下的才算賺賠，再一段段連乘成報酬 %（時間加權）。" +
                    "轉薪水進來不算上漲，本金變大也不會把 % 稀釋。出入金算：選的帳戶的入金、出金、調整的差額、" +
                    "沒開現金管理帳戶的買賣和股息、期貨出入金、其他資產開始算或改成 0 的金額（勾了「這是現金」的每次增減都算）；帳戶之間互轉兩邊抵掉。" +
                    "淨值模式另外把借款、還款也當出入金，% 用淨值當分母，看自己的錢的報酬。點一下或按住拖動看每天的數字。" +
                    (if (uiState.points.any { it.manual }) "手動記的點前後那段不扣出入金：資產模式那段入金會算成上漲，淨值模式看淨值變化。" else "")
            } else {
                "以區間第一天為 0%，看${uiState.chartValue.label}往上或往下多少，入金也會算成上漲。點一下或按住拖動看每天的數字。" +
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
 * 折線圖：有百分比時畫百分比並加一條 0% 虛線；第一天 ≤ 0 算不出百分比時改畫金額（淨值可能是負的）。
 * @param amounts 算不出百分比時畫的金額，和 points 一一對應
 * 點一下選最近的點，按住後拖動可沿線移動，再點同一點取消（同首頁資產走勢）。
 */
@Composable
private fun TotalAssetLineChart(
    points: List<TotalAssetSnapshot>,
    percents: List<Double>,
    amounts: List<Long>,
    value: TotalAssetChartValue
) {
    val usePercent = percents.size == points.size
    val values = if (usePercent) percents else amounts.map { it.toDouble() }
    // 2026-12-22：橫軸照日期排（手動補的點一個月一筆，不能和一天一筆的自動紀錄一樣寬）
    val xFractions = remember(points) { TotalAssetChartCalculator.xFractions(points) }
    var selected by remember(points, value) { mutableStateOf<Int?>(null) }
    val lineColor = themedColor(OriginalLineColor, MaterialTheme.colorScheme.primary)
    fun nearest(x: Float, width: Float): Int? =
        TotalAssetChartCalculator.nearestIndex(xFractions, if (width > 0f) (x / width).toDouble() else 0.0)

    Column(modifier = Modifier.fillMaxSize()) {
        val label = selected?.let { index ->
            val point = points[index]
            val percentText = if (usePercent) "  ${signedPercent(percents[index])}" else ""
            val manualText = if (point.manual) "（手動）" else ""
            "${point.date}$manualText  ${HedgeFormat.money(value.of(point))}$percentText"
        } ?: " "
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(8.dp)
                .pointerInput(points, value) {
                    detectTapGestures { offset ->
                        val index = nearest(offset.x, size.width.toFloat())
                        selected = if (index == selected) null else index
                    }
                }
                .pointerInput(points, value) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { offset ->
                            selected = nearest(offset.x, size.width.toFloat())
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            selected = nearest(change.position.x, size.width.toFloat())
                        }
                    )
                }
        ) {
            // 百分比時把 0% 一定放進範圍內，基準線才看得到
            val maxVal = if (usePercent) maxOf(values.max(), 0.0) else values.max()
            val minVal = if (usePercent) minOf(values.min(), 0.0) else values.min()
            val range = (maxVal - minVal).takeIf { it > 0 }
            fun y(value: Double): Float {
                val ratio = if (range != null) ((value - minVal) / range).toFloat() else 0.5f
                return size.height - ratio * size.height
            }

            if (usePercent) {
                val zeroY = y(0.0)
                drawLine(
                    color = Color.Gray,
                    start = Offset(0f, zeroY),
                    end = Offset(size.width, zeroY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
                )
            }

            val offsets = values.mapIndexed { index, value -> Offset((xFractions[index] * size.width).toFloat(), y(value)) }
            val path = Path().apply {
                offsets.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            }
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )

            selected?.let { index ->
                val point = offsets[index]
                drawLine(
                    color = Color.Gray,
                    start = Offset(point.x, 0f),
                    end = Offset(point.x, size.height),
                    strokeWidth = 1.dp.toPx()
                )
                drawCircle(color = lineColor, radius = 5.dp.toPx(), center = point)
            }
        }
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

private fun signedPercent(value: Double): String =
    (if (value >= 0) "+" else "") + String.format(Locale.US, "%.2f", value) + "%"
