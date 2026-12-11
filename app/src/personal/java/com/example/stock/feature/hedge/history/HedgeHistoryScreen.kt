package com.example.stock.feature.hedge.history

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.hedge.model.HedgeSnapshot
import com.example.stock.core.domain.hedge.model.RebalanceRecord
import com.example.stock.feature.hedge.common.HedgeConfirmDialog
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeScaffold

/**
 * 紀錄頁（避險功能架構 8.4）：再平衡紀錄、快照歷史。唯讀，只能刪除輸入錯的那一筆。
 */
@Composable
fun HedgeHistoryScreen(
    onBack: () -> Unit,
    viewModel: HedgeHistoryViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    var recordToDelete by remember { mutableStateOf<RebalanceRecord?>(null) }
    var snapshotToDelete by remember { mutableStateOf<HedgeSnapshot?>(null) }

    HedgeScaffold(title = "紀錄", onBack = onBack) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SecondaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("再平衡（${uiState.rebalanceRecords.size}）") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("週快照（${uiState.snapshots.size}）") }
                )
            }

            when {
                uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                selectedTab == 0 -> HistoryList(
                    items = uiState.rebalanceRecords,
                    emptyText = "還沒有再平衡紀錄。到週檢視頁按「記錄再平衡」建立基準。",
                    key = { it.id }
                ) { record ->
                    RebalanceRecordCard(record = record, onDelete = { recordToDelete = record })
                }

                else -> HistoryList(
                    items = uiState.snapshots,
                    emptyText = "還沒有週快照。到週檢視頁按「儲存本週快照」。",
                    key = { it.date.toString() }
                ) { snapshot ->
                    SnapshotCard(snapshot = snapshot, onDelete = { snapshotToDelete = snapshot })
                }
            }
        }
    }

    recordToDelete?.let { record ->
        HedgeConfirmDialog(
            title = "刪除這筆再平衡紀錄？",
            message = "${record.date}（${record.reason.label()}）。如果它是最新的一筆，檢查點會改用前一筆的基礎起算。",
            onConfirm = {
                viewModel.deleteRebalanceRecord(record.id)
                recordToDelete = null
            },
            onDismiss = { recordToDelete = null }
        )
    }

    snapshotToDelete?.let { snapshot ->
        HedgeConfirmDialog(
            title = "刪除這筆快照？",
            message = "${snapshot.date} 的快照。刪除後無法復原。",
            onConfirm = {
                viewModel.deleteSnapshot(snapshot.date)
                snapshotToDelete = null
            },
            onDismiss = { snapshotToDelete = null }
        )
    }
}

@Composable
private fun <T> HistoryList(
    items: List<T>,
    emptyText: String,
    key: (T) -> Any,
    itemContent: @Composable (T) -> Unit
) {
    if (items.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            HedgeHint(emptyText)
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(items, key = key) { item -> itemContent(item) }
    }
}

@Composable
private fun RebalanceRecordCard(record: RebalanceRecord, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "${record.date}　${record.reason.label()}",
                    style = MaterialTheme.typography.titleSmall
                )
                HedgeLabelValue("避險基礎", HedgeFormat.money(record.weightedBaseValue))
                // 卡 55：舊紀錄沒有實際市值
                HedgeLabelValue("實際市值", record.actualMarketValue?.let { HedgeFormat.money(it) } ?: "—")
                HedgeLabelValue("淨空單名目", HedgeFormat.money(record.shortNotional))
                HedgeLabelValue(
                    "口數",
                    if (record.lotsBefore == record.lotsAfter) {
                        "${record.lotsAfter} 口（檢查後不動）"
                    } else {
                        "${record.lotsBefore} → ${record.lotsAfter} 口"
                    }
                )
                HedgeLabelValue(
                    "比例",
                    "${record.ratioBeforeBp?.let { HedgeFormat.bp(it) } ?: "—"} → ${HedgeFormat.bp(record.ratioAfterBp)}"
                )
                if (record.note.isNotBlank()) HedgeHint(record.note)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "刪除")
            }
        }
    }
}

@Composable
private fun SnapshotCard(snapshot: HedgeSnapshot, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(text = snapshot.date.toString(), style = MaterialTheme.typography.titleSmall)
                HedgeLabelValue("避險基礎", HedgeFormat.money(snapshot.weightedBaseValue))
                HedgeLabelValue("淨空單名目", HedgeFormat.money(snapshot.shortNotional))
                HedgeLabelValue("避險比例", HedgeFormat.bp(snapshot.ratioBp))
                HedgeLabelValue("空單口數", "${snapshot.shortLots} 口")
                HedgeLabelValue("維持率", snapshot.maintenancePct?.let { "$it%" } ?: "—")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "刪除")
            }
        }
    }
}
