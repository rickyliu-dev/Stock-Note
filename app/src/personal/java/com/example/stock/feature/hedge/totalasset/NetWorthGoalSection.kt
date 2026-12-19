package com.example.stock.feature.hedge.totalasset

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.totalasset.NetWorthGoalCalculator
import com.example.stock.core.domain.totalasset.NetWorthGoalProgress
import com.example.stock.core.domain.widget.AssetWidgetText
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeNumberField
import com.example.stock.feature.hedge.common.HedgeSectionCard
import java.util.Locale

/**
 * 淨值目標（2026-12-19）：目前進度，和照最近一年的速度直線推算大概哪年到。
 * 目標存在 DataStore，填「萬」。
 */
@Composable
internal fun NetWorthGoalSection(
    goal: Long?,
    progress: NetWorthGoalProgress?,
    onSave: (wanText: String, onResult: (String?) -> Unit) -> Unit
) {
    var editing by remember { mutableStateOf(false) }
    HedgeSectionCard(title = "淨值目標") {
        when {
            goal == null -> HedgeHint("設一個淨值目標（例如 1000 萬），這裡會顯示進度和照現在速度大概哪年到。")
            progress == null -> {
                HedgeLabelValue("目標", AssetWidgetText.money(goal))
                HedgeHint("還沒有整體資產紀錄，打開首頁更新報價後會算。")
            }
            else -> ProgressContent(progress)
        }
        TextButton(onClick = { editing = true }) { Text(if (goal == null) "設定目標" else "改目標") }
    }
    if (editing) {
        GoalDialog(
            initialWan = goal?.let { (it / 10_000L).toString() }.orEmpty(),
            onDismiss = { editing = false },
            onConfirm = { text, onResult ->
                onSave(text) { error ->
                    onResult(error)
                    if (error == null) editing = false
                }
            }
        )
    }
}

@Composable
private fun ProgressContent(progress: NetWorthGoalProgress) {
    HedgeLabelValue("目標", AssetWidgetText.money(progress.goal))
    HedgeLabelValue("現在淨值", HedgeFormat.money(progress.current), emphasized = true)
    LinearProgressIndicator(
        progress = { progress.fraction.toFloat().coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth()
    )
    HedgeLabelValue("進度", String.format(Locale.US, "%.1f%%", progress.fraction * 100))
    if (progress.reached) {
        HedgeHint("已經達到目標了。")
        return
    }
    HedgeLabelValue("還差", HedgeFormat.money(progress.remaining))
    val pace = progress.pace
    if (pace == null) {
        HedgeHint("紀錄不到 ${NetWorthGoalCalculator.MIN_DAYS} 天，還算不出速度。")
        return
    }
    HedgeLabelValue("最近平均每月", HedgeFormat.signedMoney(pace.monthlyGain))
    val projected = pace.projectedDate
    HedgeLabelValue(
        "照這個速度",
        if (projected == null) "到不了" else "約 ${projected.year} 年 ${projected.monthNumber} 月"
    )
    HedgeHint(
        "怎麼算的：用 ${pace.fromDate} 到 ${progress.currentDate}（約 ${String.format(Locale.US, "%.0f", pace.months)} 個月）" +
            "淨值的變化，算平均每月增加多少，直線往後推。不算投資複利、加薪或之後還完負債，只是粗估。" +
            (if (pace.includesEstimated) "前面有往前推估的點（虛線那段），數字會比較粗。" else "")
    )
}

@Composable
private fun GoalDialog(
    initialWan: String,
    onDismiss: () -> Unit,
    onConfirm: (text: String, onResult: (String?) -> Unit) -> Unit
) {
    var text by remember { mutableStateOf(initialWan) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("淨值目標") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HedgeNumberField(
                    value = text,
                    onValueChange = {
                        text = it
                        error = null
                    },
                    label = "目標淨值（萬）",
                    supportingText = "例如 1000 就是 1000 萬；清空再儲存就是不設目標"
                )
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            Row { TextButton(onClick = onDismiss) { Text("取消") } }
        }
    )
}
