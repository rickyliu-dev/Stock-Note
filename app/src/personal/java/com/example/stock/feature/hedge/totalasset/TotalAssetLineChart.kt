package com.example.stock.feature.hedge.totalasset

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.totalasset.ChartDateTick
import com.example.stock.core.domain.totalasset.TotalAssetChartAxis
import com.example.stock.core.domain.totalasset.TotalAssetChartCalculator
import com.example.stock.core.domain.totalasset.TotalAssetChartValue
import com.example.stock.core.domain.totalasset.TotalAssetSnapshot
import com.example.stock.core.ui.theme.themedColor
import com.example.stock.feature.hedge.common.HedgeFormat

/** 折線的顏色：跟主題，紫（原本）維持藍色 */
private val OriginalLineColor = Color(0xFF2196F3)

/**
 * 整體資產的折線圖，左邊標金額或 %，下面標日期（2026-12-24 Ricky：X、Y 軸補上時間和金額）。
 *
 * 扣掉出入金時線是時間加權的報酬，對不到任何一個金額，所以左邊標 %；不扣時標金額（線的形狀和 % 一樣）。
 * 算不出 % 時（第一天 ≤ 0，淨值可能是負的）一律標金額。虛線是區間第一天的高度（% 時就是 0%）。
 * 點一下選最近的點，按住後拖動可沿線移動，再點同一點取消（同首頁資產走勢）。
 *
 * @param amounts 和 points 一一對應的金額，刪掉的其他資產已經加回來
 */
@Composable
internal fun TotalAssetLineChart(
    points: List<TotalAssetSnapshot>,
    percents: List<Double>,
    amounts: List<Long>,
    value: TotalAssetChartValue,
    flowAdjusted: Boolean
) {
    val hasPercent = percents.size == points.size
    val showPercent = flowAdjusted && hasPercent
    val values = if (showPercent) percents else amounts.map { it.toDouble() }
    var selected by remember(points, value) { mutableStateOf<Int?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        val label = selected?.let { index ->
            val point = points[index]
            val percentText = if (hasPercent) "  ${signedPercent(percents[index])}" else ""
            val manualText = if (point.manual) "（手動）" else ""
            "${point.date}$manualText  ${HedgeFormat.money(value.of(point))}$percentText"
        } ?: " "
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
        )
        ChartWithAxes(
            points = points,
            values = values,
            showPercent = showPercent,
            selected = selected,
            onSelect = { selected = it },
            modifier = Modifier.fillMaxWidth().weight(1f).padding(8.dp)
        )
    }
}

@Composable
private fun ChartWithAxes(
    points: List<TotalAssetSnapshot>,
    values: List<Double>,
    showPercent: Boolean,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer(cacheSize = 32)
    val labelStyle = MaterialTheme.typography.labelSmall
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val lineColor = themedColor(OriginalLineColor, MaterialTheme.colorScheme.primary)

    // 橫軸照日期排（2026-12-22）：手動補的點一個月一筆，不能和一天一筆的自動紀錄一樣寬
    val xFractions = remember(points) { TotalAssetChartCalculator.xFractions(points) }
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val fullWidth = constraints.maxWidth.toFloat()
        val labelGap = with(density) { 6.dp.toPx() }
        val dateGap = with(density) { 10.dp.toPx() }
        // 系統字放很大時少標幾個，縱軸的字才不會疊在一起（上下的字和日期共佔約三行）
        val labelHeight = remember(measurer, labelStyle) { measurer.measure("0", labelStyle).size.height }
        val maxIntervals = ((constraints.maxHeight - labelHeight * 3) / (labelHeight * 1.15f)).toInt()
            .coerceIn(4, TotalAssetChartAxis.MAX_VALUE_INTERVALS)
        val scale = remember(values, showPercent, maxIntervals) {
            TotalAssetChartAxis.valueScale(values, if (showPercent) 0.0 else 1.0, maxIntervals)
        }
        val valueLabels = remember(scale, showPercent, measurer, labelStyle) {
            scale.ticks.map { tick ->
                val text = if (showPercent) {
                    TotalAssetChartAxis.percentLabel(tick, scale)
                } else {
                    TotalAssetChartAxis.amountLabel(tick, scale)
                }
                measurer.measure(text, labelStyle, maxLines = 1)
            }
        }
        // 折線畫在標籤右邊；點選時也要扣掉這段寬度才會對到點
        val plotLeft = valueLabels.maxOf { it.size.width } + labelGap
        val plotWidth = (fullWidth - plotLeft).coerceAtLeast(1f)
        fun nearest(x: Float): Int? =
            TotalAssetChartCalculator.nearestIndex(xFractions, ((x - plotLeft) / plotWidth).toDouble())

        // 日期置中對齊刻度，最左和最右的不超出圖
        fun dateLeft(tick: ChartDateTick, textWidth: Int): Float =
            (plotLeft + (tick.fraction * plotWidth).toFloat() - textWidth / 2f)
                .coerceIn(0f, (fullWidth - textWidth).coerceAtLeast(0f))

        val dateLabels = remember(points, plotLeft, plotWidth, measurer, labelStyle) {
            fun measure(tick: ChartDateTick) = measurer.measure(tick.label, labelStyle, maxLines = 1)
            TotalAssetChartAxis.dateTicks(points.first().date, points.last().date) { ticks ->
                ticks.zipWithNext().all { (left, right) ->
                    val leftWidth = measure(left).size.width
                    dateLeft(left, leftWidth) + leftWidth + dateGap <= dateLeft(right, measure(right).size.width)
                }
            }.map { it to measure(it) }
        }

        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(points, plotLeft, plotWidth, selected) {
                    detectTapGestures { offset ->
                        val index = nearest(offset.x)
                        onSelect(if (index == selected) null else index)
                    }
                }
                .pointerInput(points, plotLeft, plotWidth) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { offset -> onSelect(nearest(offset.x)) },
                        onDrag = { change, _ ->
                            change.consume()
                            onSelect(nearest(change.position.x))
                        }
                    )
                }
        ) {
            // 上下各留半個字高，最高和最低的刻度才不會被切掉
            val halfLabel = valueLabels.maxOf { it.size.height } / 2f
            val dateHeight = dateLabels.maxOf { it.second.size.height }
            val plotTop = halfLabel
            val plotBottom = size.height - dateHeight - halfLabel - 2.dp.toPx()
            fun x(fraction: Double): Float = plotLeft + (fraction * plotWidth).toFloat()
            fun y(value: Double): Float = plotBottom - (scale.fraction(value) * (plotBottom - plotTop)).toFloat()

            scale.ticks.forEachIndexed { index, tick ->
                val text = valueLabels[index]
                val tickY = y(tick)
                drawLine(gridColor, Offset(plotLeft, tickY), Offset(size.width, tickY), strokeWidth = 1.dp.toPx())
                drawText(
                    textLayoutResult = text,
                    color = labelColor,
                    topLeft = Offset(plotLeft - labelGap - text.size.width, tickY - text.size.height / 2f)
                )
            }
            dateLabels.forEach { (tick, text) ->
                val tickX = x(tick.fraction)
                drawLine(gridColor, Offset(tickX, plotBottom), Offset(tickX, plotBottom + 4.dp.toPx()), strokeWidth = 1.dp.toPx())
                drawText(
                    textLayoutResult = text,
                    color = labelColor,
                    topLeft = Offset(dateLeft(tick, text.size.width), size.height - text.size.height)
                )
            }

            val firstDayY = y(values.first())
            drawLine(
                color = Color.Gray,
                start = Offset(plotLeft, firstDayY),
                end = Offset(size.width, firstDayY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
            )

            val offsets = values.mapIndexed { index, value -> Offset(x(xFractions[index]), y(value)) }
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
                    start = Offset(point.x, plotTop),
                    end = Offset(point.x, plotBottom),
                    strokeWidth = 1.dp.toPx()
                )
                drawCircle(color = lineColor, radius = 5.dp.toPx(), center = point)
            }
        }
    }
}
