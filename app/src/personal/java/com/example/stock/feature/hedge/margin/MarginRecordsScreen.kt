package com.example.stock.feature.hedge.margin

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.feature.hedge.common.HedgeConfirmDialog
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeScaffold

/**
 * 維持率紀錄頁（避險功能架構 8.4）：新增（權益數、原始保證金合計）＋歷史清單。
 */
@Composable
fun MarginRecordsScreen(
    onBack: () -> Unit,
    viewModel: MarginRecordsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showAddDialog by remember { mutableStateOf(false) }
    var itemToDelete by remember { mutableStateOf<MarginRecordItem?>(null) }

    HedgeScaffold(
        title = "維持率紀錄",
        onBack = onBack,
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "輸入維持率")
            }
        }
    ) { padding ->
        when {
            uiState.isLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            uiState.items.isEmpty() -> Box(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                HedgeHint("還沒有維持率紀錄。按右下角的 ＋ 輸入期貨帳戶的權益數與原始保證金合計。")
            }

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(uiState.items, key = { it.record.id }) { item ->
                    MarginRecordCard(item = item, rules = uiState.rules, onDelete = { itemToDelete = item })
                }
            }
        }
    }

    if (showAddDialog) {
        MarginRecordDialog(
            today = uiState.today,
            defaultOriginalMarginTotal = uiState.defaultOriginalMarginTotal,
            showMarginSetupHint = uiState.hasOpenPositions && uiState.defaultOriginalMarginTotal == null,
            onDismiss = { showAddDialog = false },
            onConfirm = { date, equityText, marginText, note, onResult ->
                viewModel.addRecord(date, equityText, marginText, note) { error ->
                    onResult(error)
                    if (error == null) showAddDialog = false
                }
            }
        )
    }

    itemToDelete?.let { item ->
        HedgeConfirmDialog(
            title = "刪除這筆維持率紀錄？",
            message = "${item.record.date}，權益數 ${HedgeFormat.money(item.record.equity)}。刪除後無法復原。",
            onConfirm = {
                viewModel.deleteRecord(item.record.id)
                itemToDelete = null
            },
            onDismiss = { itemToDelete = null }
        )
    }
}

@Composable
private fun MarginRecordCard(item: MarginRecordItem, rules: HedgeRules, onDelete: () -> Unit) {
    val status = item.maintenance.status
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = item.record.date.toString(),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = item.maintenance.ratioText(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = status.color()
                    )
                }
                HedgeLabelValue("狀態", status.label(rules), valueColor = status.color())
                HedgeLabelValue("權益數", HedgeFormat.money(item.record.equity))
                HedgeLabelValue("原始保證金合計", HedgeFormat.money(item.record.originalMarginTotal))
                HedgeLabelValue("可出金", HedgeFormat.money(item.maintenance.withdrawable))
                if (item.record.note.isNotBlank()) HedgeHint(item.record.note)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "刪除")
            }
        }
    }
}
