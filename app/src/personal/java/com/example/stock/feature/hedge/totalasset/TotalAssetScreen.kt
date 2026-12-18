package com.example.stock.feature.hedge.totalasset

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.totalasset.TotalAssetChartValue
import com.example.stock.core.domain.totalasset.TotalAssetRange
import com.example.stock.core.domain.totalasset.TotalAssetSnapshot
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeRoutes
import com.example.stock.feature.hedge.common.HedgeScaffold
import com.example.stock.feature.hedge.common.HedgeSectionCard
import com.example.stock.feature.home.component.ChartPointLocator
import java.util.Locale

private val UpColor = Color(0xFFE53935)
private val DownColor = Color(0xFF43A047)
private val LineColor = Color(0xFF2196F3)

/**
 * 整體資產頁（2026-12-18，只有 Pro）：期貨權益數＋現金＋選的帳戶股票現值，看區間第一天到最後一天的漲跌 %。
 * 和首頁各帳戶的資產走勢分開，方便對照。入口在避險頁期貨分頁底下的清單。
 * 2026-12-18：多顯示質押和貸款的負債與淨值，圖可以切換畫資產或淨值。
 */
@Composable
fun TotalAssetScreen(
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    viewModel: TotalAssetViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HedgeScaffold(title = "整體資產（含避險）", onBack = onBack) { padding ->
        if (!uiState.isLoaded) {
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LatestSection(
                latest = uiState.latest,
                hasDebtRecords = uiState.hasDebtRecords,
                onManageDebts = { onNavigate(HedgeRoutes.DEBTS) }
            )
            ChartSection(
                uiState = uiState,
                onRangeSelected = viewModel::selectRange,
                onValueSelected = viewModel::selectChartValue
            )
            AccountsSection(
                uiState = uiState,
                onCheckedChange = viewModel::setAccountChecked,
                onFollowAll = viewModel::followAllAccounts
            )
            HedgeHint(
                "每天打開首頁更新報價、或打開這頁時存一筆，同一天只留最後一筆；期貨權益不回補，從開始用這頁那天算起。" +
                    "轉薪水等入金進選的帳戶也會算成上漲；改帳戶選擇只影響今天以後的點。"
            )
        }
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
        HedgeLabelValue("期貨權益數", HedgeFormat.money(latest.futuresEquity))
        if (!latest.hasFuturesEquity) {
            HedgeHint("還沒有輸入過權益數，期貨先算 0。到避險頁的維持率輸入一次就會算進來。", isError = true)
        }
        HedgeLabelValue("現金", HedgeFormat.money(latest.cash))
        HedgeLabelValue("股票現值", HedgeFormat.money(latest.stockValue))
        HedgeLabelValue("資產合計", HedgeFormat.money(latest.total), emphasized = true)
        HedgeLabelValue("負債（質押＋貸款）", HedgeFormat.money(-(latest.debt ?: 0L)))
        HedgeLabelValue("淨值", HedgeFormat.money(latest.net), emphasized = true)
        if (!hasDebtRecords) HedgeHint("還沒有質押或貸款紀錄，淨值和資產合計一樣。")
        HedgeHint("${latest.date} 存的；期貨權益數用避險頁的估算權益數，估算不出來時用最後一次輸入的。")
        TextButton(onClick = onManageDebts) { Text("管理質押和貸款") }
    }
}

@Composable
private fun ChartSection(
    uiState: TotalAssetUiState,
    onRangeSelected: (TotalAssetRange) -> Unit,
    onValueSelected: (TotalAssetChartValue) -> Unit
) {
    HedgeSectionCard(title = "區間漲跌") {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TotalAssetChartValue.entries.forEach { value ->
                FilterChip(
                    selected = uiState.chartValue == value,
                    onClick = { onValueSelected(value) },
                    label = { Text(value.label) }
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TotalAssetRange.entries.forEach { range ->
                FilterChip(
                    selected = uiState.range == range,
                    onClick = { onRangeSelected(range) },
                    label = { Text(range.label) }
                )
            }
        }
        val change = uiState.periodChange
        if (change != null) {
            val percentText = change.percent?.let { " (${signedPercent(it)})" } ?: ""
            HedgeLabelValue(
                label = "${change.startDate} ~ ${change.endDate}",
                value = HedgeFormat.signedMoney(change.change) + percentText,
                valueColor = if (change.change >= 0) UpColor else DownColor,
                emphasized = true
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (uiState.points.size < 2) {
                Text(
                    text = "每天會存一筆整體資產\n累積兩天以上就會畫出走勢",
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            } else {
                TotalAssetLineChart(points = uiState.points, percents = uiState.percents, value = uiState.chartValue)
            }
        }
        HedgeHint(
            "以區間第一天為 0%，看${uiState.chartValue.label}往上或往下多少。點一下或按住拖動看每天的數字。" +
                "淨值 = 資產合計 − 質押和貸款；用質押借錢買股票時，資產會變多，淨值不會。"
        )
    }
}

/**
 * 折線圖：有百分比時畫百分比並加一條 0% 虛線；第一天 ≤ 0 算不出百分比時改畫金額（淨值可能是負的）。
 * 點一下選最近的點，按住後拖動可沿線移動，再點同一點取消（同首頁資產走勢）。
 */
@Composable
private fun TotalAssetLineChart(
    points: List<TotalAssetSnapshot>,
    percents: List<Double>,
    value: TotalAssetChartValue
) {
    val usePercent = percents.size == points.size
    val values = if (usePercent) percents else points.map { value.of(it).toDouble() }
    var selected by remember(points, value) { mutableStateOf<Int?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        val label = selected?.let { index ->
            val point = points[index]
            val percentText = if (usePercent) "  ${signedPercent(percents[index])}" else ""
            "${point.date}  ${HedgeFormat.money(value.of(point))}$percentText"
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
                        val index = ChartPointLocator.nearestIndex(offset.x, size.width.toFloat(), values.size)
                        selected = if (index == selected) null else index
                    }
                }
                .pointerInput(points, value) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { offset ->
                            selected = ChartPointLocator.nearestIndex(offset.x, size.width.toFloat(), values.size)
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            selected = ChartPointLocator.nearestIndex(change.position.x, size.width.toFloat(), values.size)
                        }
                    )
                }
        ) {
            // 百分比時把 0% 一定放進範圍內，基準線才看得到
            val maxVal = if (usePercent) maxOf(values.max(), 0.0) else values.max()
            val minVal = if (usePercent) minOf(values.min(), 0.0) else values.min()
            val range = (maxVal - minVal).takeIf { it > 0 }
            val stepX = size.width / (values.size - 1)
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

            val offsets = values.mapIndexed { index, value -> Offset(index * stepX, y(value)) }
            val path = Path().apply {
                offsets.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            }
            drawPath(
                path = path,
                color = LineColor,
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
                drawCircle(color = LineColor, radius = 5.dp.toPx(), center = point)
            }
        }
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
