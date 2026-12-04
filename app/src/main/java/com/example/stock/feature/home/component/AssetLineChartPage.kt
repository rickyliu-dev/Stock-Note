package com.example.stock.feature.home.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.FilterChip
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
import com.example.stock.core.data.model.AssetHistoryRange
import com.example.stock.core.domain.asset.AssetChartCalculator
import com.example.stock.core.domain.asset.AssetChartMode
import com.example.stock.core.domain.asset.AssetHistoryPoint
import com.example.stock.core.ui.component.toCurrencyString

private val LineColor = Color(0xFF2196F3)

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
                FilterChip(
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
                    color = if (item == mode) Color(0xFFEF4444) else Color.Gray,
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
                .background(Color(0xFFF8F8F8), RoundedCornerShape(8.dp)),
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
                AssetLineChart(values)
            }
        }
    }
}

private fun Double.signed(decimals: Int = 0): String =
    (if (this >= 0) "+" else "") + toCurrencyString(decimals)

private fun profitColor(value: Double): Color =
    if (value >= 0) Color(0xFFE53935) else Color(0xFF43A047)

@Composable
private fun AssetLineChart(values: List<Double>) {
    Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        val maxVal = values.max()
        val minVal = values.min()
        // 數值完全相同時畫在正中間
        val range = (maxVal - minVal).takeIf { it > 0 }
        val stepX = size.width / (values.size - 1)

        val points = values.mapIndexed { index, value ->
            val ratio = if (range != null) ((value - minVal) / range).toFloat() else 0.5f
            Offset(index * stepX, size.height - ratio * size.height)
        }

        val linePath = Path().apply {
            points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
        }
        val fillPath = Path().apply {
            addPath(linePath)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(listOf(LineColor.copy(alpha = 0.25f), Color.Transparent))
        )
        drawPath(
            path = linePath,
            color = LineColor,
            style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawCircle(LineColor, radius = 6f, center = points.last())
    }
}
