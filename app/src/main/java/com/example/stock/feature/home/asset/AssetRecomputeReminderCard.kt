package com.example.stock.feature.home.asset

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.util.AssetBackfillState

/**
 * 首頁的資產走勢重算提醒（2026-12-18）：交易改動後提示走勢過期，按「重算走勢」才重算。
 * 沒有要提醒、也沒有在重算時整塊不顯示。
 */
@Composable
fun AssetRecomputeReminderCard(viewModel: AssetRecomputeReminderViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val backfill = uiState.backfill
    val inProgress = backfill is AssetBackfillState.Waiting || backfill is AssetBackfillState.Running
    val staleFrom = uiState.staleFrom
    if (!inProgress && staleFrom == null && backfill == AssetBackfillState.Idle) return

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("資產走勢", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            when {
                inProgress -> {
                    val text = when (backfill) {
                        is AssetBackfillState.Running ->
                            if (backfill.total == 0) "正在準備重算…" else "重算中 ${backfill.done} / ${backfill.total} 天"
                        else -> "等待網路後開始重算…"
                    }
                    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 4.dp))
                    if (backfill is AssetBackfillState.Running && backfill.total > 0) {
                        LinearProgressIndicator(
                            progress = { backfill.done.toFloat() / backfill.total },
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                    }
                }
                staleFrom != null -> {
                    Text(
                        "交易紀錄有改動，走勢圖還沒反映 ${staleFrom.monthNumber}/${staleFrom.dayOfMonth} 以後的變化。" +
                            "可以全部改完再一起重算。",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "會清掉 ${staleFrom.year}/${staleFrom.monthNumber}/${staleFrom.dayOfMonth} 到昨天的點，用收盤價重補，之前的不動。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = viewModel::recompute) { Text("重算走勢") }
                    }
                }
                else -> {
                    val text = when (backfill) {
                        is AssetBackfillState.Finished -> "走勢已重算，補回 ${backfill.written} 天"
                        else -> "走勢重算沒完成，已補的會保留，晚上會再接著補"
                    }
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = viewModel::dismissResult) { Text("知道了") }
                    }
                }
            }
        }
    }
}
