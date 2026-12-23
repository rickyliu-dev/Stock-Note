package com.example.stock.feature.home.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.stock.core.ui.component.SelectChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.stock.core.domain.model.AssetHistoryRange
import com.example.stock.core.domain.asset.AssetChartCalculator
import com.example.stock.core.domain.asset.AssetChartMode
import com.example.stock.core.domain.asset.AssetHistoryPoint
import com.example.stock.core.ui.component.toCurrencyString
import com.example.stock.core.ui.theme.themedColor

/** 折線的顏色：跟主題，紫（原本）維持藍色 */
private val OriginalLineColor = Color(0xFF2196F3)

@Composable
fun AssetLineChartPage(
    historyData: List<AssetHistoryPoint>,
    selectedRange: AssetHistoryRange,
    onRangeSelected: (AssetHistoryRange) -> Unit,
    mode: AssetChartMode = AssetChartMode.TOTAL_ASSETS,
    onModeSelected: (AssetChartMode) -> Unit = {}
) {
    val values = AssetChartCalculator.values(historyData, mode)
    val periodChange = AssetChartCalculator.periodChange(historyData, mode)

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 8.dp)) {
        // 1. 時間範圍選擇器
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            AssetHistoryRange.entries.forEach { range ->
                SelectChip(
                    selected = selectedRange == range,
                    onClick = { onRangeSelected(range) },
                    label = { Text(range.label) },
                    modifier = Modifier.height(32.dp)
                )
            }
        }

        // 2. 顯示模式（總資產／累積損益）與期間變化
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AssetChartMode.entries.forEachIndexed { index, item ->
                if (index > 0) {
                    Text(" | ", fontSize = 12.sp, color = Color.LightGray)
                }
                Text(
                    text = item.label,
                    fontSize = 12.sp,
                    fontWeight = if (item == mode) FontWeight.Bold else FontWeight.Normal,
                    color = if (item == mode) MaterialTheme.colorScheme.secondary else Color.Gray,
                    modifier = Modifier.clickable { onModeSelected(item) }
                )
            }
            Spacer(Modifier.weight(1f))
            if (periodChange != null) {
                Text(
                    "${periodChange.startDate.substring(5)} ~ ${periodChange.endDate.substring(5)}  ",
                    fontSize = 12.sp,
                    color = Color.Gray
                )
                val percentText = periodChange.percent?.let { " (${it.signed(2)}%)" } ?: ""
                Text(
                    "${periodChange.change.signed()}$percentText",
                    fontSize = 12.sp,
                    color = profitColor(periodChange.change)
                )
            }
        }
        // 總資產模式：拆出期間內的投入與損益（舊資料沒有投入本金時不顯示）
        if (periodChange?.investedChange != null && periodChange.profitChange != null) {
            Text(
                "其中投入 ${periodChange.investedChange.signed()}、損益 ${periodChange.profitChange.signed()}",
                fontSize = 11.sp,
                color = Color.Gray,
                textAlign = TextAlign.End,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // 3. 折線圖
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(top = 4.dp)
                .background(
                    themedColor(Color(0xFFF8F8F8), MaterialTheme.colorScheme.background),
                    RoundedCornerShape(8.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            if (values.size < 2) {
                Text(
                    text = if (mode == AssetChartMode.CUMULATIVE_PROFIT && historyData.size >= 2) {
                        "累積損益從這次更新後開始記錄\n累積兩天以上就會畫出走勢"
                    } else {
                        "每天開啟 App 時會記錄一次總資產\n累積兩天以上就會畫出走勢"
                    },
                    color = Color.Gray,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
            } else {
                AssetLineChart(
                    points = AssetChartCalculator.visiblePoints(historyData, mode),
                    values = values,
                    mode = mode
                )
            }
        }
    }
}

private fun Double.signed(decimals: Int = 0): String =
    (if (this >= 0) "+" else "") + toCurrencyString(decimals)

private fun profitColor(value: Double): Color =
    if (value >= 0) Color(0xFFE53935) else Color(0xFF43A047)

/**
 * 資產走勢折線圖。雜項 17：點一下選最近的點（垂直線＋圓點＋上方標籤）；按住後拖動可沿線移動，
 * 不會和看板左右翻頁搶手勢。再點同一點或點標籤取消；資料（範圍、模式）變了也會取消。
 *
 * @param points 與 [values] 一一對應的點（AssetChartCalculator.visiblePoints）
 */
@Composable
private fun AssetLineChart(points: List<AssetHistoryPoint>, values: List<Double>, mode: AssetChartMode) {
    var selected by remember(values) { mutableStateOf<Int?>(null) }
    val lineColor = themedColor(OriginalLineColor, MaterialTheme.colorScheme.primary)

    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
                .pointerInput(values) {
                    detectTapGestures { offset ->
                        val index = ChartPointLocator.nearestIndex(offset.x, size.width.toFloat(), values.size)
                        selected = if (index == selected) null else index
                    }
                }
                .pointerInput(values) {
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
            val maxVal = values.max()
            val minVal = values.min()
            // 數值完全相同時畫在正中間
            val range = (maxVal - minVal).takeIf { it > 0 }
            val stepX = size.width / (values.size - 1)

            val offsets = values.mapIndexed { index, value ->
                val ratio = if (range != null) ((value - minVal) / range).toFloat() else 0.5f
                Offset(index * stepX, size.height - ratio * size.height)
            }

            val linePath = Path().apply {
                offsets.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(offsets.last().x, size.height)
                lineTo(offsets.first().x, size.height)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(listOf(lineColor.copy(alpha = 0.25f), Color.Transparent))
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            val selectedOffset = selected?.let { offsets.getOrNull(it) }
            if (selectedOffset != null) {
                drawLine(
                    color = Color.Gray,
                    start = Offset(selectedOffset.x, 0f),
                    end = Offset(selectedOffset.x, size.height),
                    strokeWidth = 2f
                )
                drawCircle(Color.White, radius = 9f, center = selectedOffset)
                drawCircle(lineColor, radius = 6f, center = selectedOffset)
            } else {
                drawCircle(lineColor, radius = 6f, center = offsets.last())
            }
        }

        val index = selected
        val point = index?.let { points.getOrNull(it) }
        val value = index?.let { values.getOrNull(it) }
        if (point != null && value != null) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp)
                    .background(Color.White.copy(alpha = 0.9f), RoundedCornerShape(6.dp))
                    .clickable { selected = null }
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(AssetChartSelectionText.title(point, mode, value), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                AssetChartSelectionText.detail(point, mode)?.let {
                    Text(it, fontSize = 11.sp, color = Color.Gray)
                }
            }
        }
    }
}
