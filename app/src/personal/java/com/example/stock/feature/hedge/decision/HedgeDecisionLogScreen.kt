package com.example.stock.feature.hedge.decision

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.hedge.decision.HedgeDecisionKind
import com.example.stock.core.domain.hedge.decision.HedgeDecisionLog
import com.example.stock.core.domain.hedge.decision.HedgeDecisionText
import com.example.stock.core.ui.component.SelectChip
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.feature.hedge.common.HedgeConfirmDialog
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeScaffold
import com.example.stock.feature.hedge.overview.ReasonField
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/**
 * 避險決策紀錄（2026-12-19）：在避險頁切換空單比例或出金門檻預設組時記的每一筆，新的在上面。
 * 每筆有當時的維持率、避險比例和原因；原因可以補或改，輸入錯的可以刪（只刪紀錄，規則參數不動）。
 */
@Composable
fun HedgeDecisionLogScreen(
    onBack: () -> Unit,
    viewModel: HedgeDecisionLogViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleting by remember { mutableStateOf<HedgeDecisionLog?>(null) }

    HedgeScaffold(title = "決策紀錄", onBack = onBack) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SelectChip(selected = uiState.filter == null, onClick = { viewModel.setFilter(null) }, label = { Text("全部") })
                HedgeDecisionKind.entries.forEach { kind ->
                    SelectChip(
                        selected = uiState.filter == kind,
                        onClick = { viewModel.setFilter(kind) },
                        label = { Text(kind.label) }
                    )
                }
            }
            when {
                uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                uiState.logs.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    HedgeHint(
                        if (uiState.totalCount == 0) {
                            "還沒有紀錄。在避險頁切換空單比例或出金門檻預設組時，會自動記一筆，原因選填。"
                        } else {
                            "這一類還沒有紀錄。"
                        }
                    )
                }

                else -> LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.logs, key = { it.id }) { log ->
                        DecisionCard(log = log, onEditReason = { editingId = log.id }, onDelete = { deleting = log })
                    }
                }
            }
        }
    }

    uiState.logs.firstOrNull { it.id == editingId }?.let { log ->
        ReasonDialog(
            initial = log.reason,
            onDismiss = { editingId = null },
            onConfirm = { reason ->
                viewModel.saveReason(log.id, reason)
                editingId = null
            }
        )
    }

    deleting?.let { log ->
        HedgeConfirmDialog(
            title = "刪除這筆決策紀錄？",
            message = "${log.date} ${log.kind.label}切到「${log.toName}」。只刪紀錄，現在的規則參數不會變。",
            onConfirm = {
                viewModel.delete(log.id)
                deleting = null
            },
            onDismiss = { deleting = null }
        )
    }
}

@Composable
private fun DecisionCard(log: HedgeDecisionLog, onEditReason: () -> Unit, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val time = log.createdAt.toLocalDateTime(TimeZone.currentSystemDefault()).time
            Text(
                text = "${log.date} ${time.hour.toString().padStart(2, '0')}:${time.minute.toString().padStart(2, '0')}・${log.kind.label}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "${log.fromName?.let { "「$it」" } ?: "不屬於任何一組"} → 「${log.toName}」",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text("${log.fromSummary} → ${log.toSummary}", style = MaterialTheme.typography.bodySmall)
            val state = listOfNotNull(
                log.maintenancePctTimes100?.let { "維持率 ${HedgeDecisionText.pctTimes100Text(it)}" },
                log.hedgeRatioBp?.let { "避險比例 ${HedgeDecisionText.bp(it)}" }
            )
            if (state.isNotEmpty()) {
                Text("當時 ${state.joinToString("、")}", style = MaterialTheme.typography.bodySmall)
            }
            Text(
                text = if (log.reason.isBlank()) "（沒有寫原因）" else "原因：${log.reason}",
                style = MaterialTheme.typography.bodyMedium,
                color = if (log.reason.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onEditReason) { Text(if (log.reason.isBlank()) "補原因" else "改原因") }
                TextButton(onClick = onDelete) { Text("刪除", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun ReasonDialog(initial: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var reason by rememberSaveable { mutableStateOf(initial) }
    InputDialog(
        onDismiss = onDismiss,
        input = reason,
        title = { Text("原因") },
        text = { ReasonField(value = reason, onValueChange = { reason = it }) },
        confirmButton = { TextButton(onClick = { onConfirm(reason) }) { Text("儲存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
