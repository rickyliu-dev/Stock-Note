package com.example.stock.feature.hedge.symbols

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.hedge.model.HedgeSymbolRow
import com.example.stock.core.ui.component.AutoSaveNote
import com.example.stock.core.ui.component.dialog.DiscardChangesDialog
import com.example.stock.core.ui.component.dialog.InputDialogProperties
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField
import com.example.stock.feature.hedge.common.HedgeScaffold

/**
 * 避險標的設定頁（避險功能架構 8.2）：依帳戶分組列出所有持股，勾選是否計入避險、設定權重，
 * 頁尾顯示避險基礎合計。
 */
@Composable
fun HedgeSymbolsScreen(
    onBack: () -> Unit,
    viewModel: HedgeSymbolsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // 正在改權重的那列，記 key（帳戶＋代號）不記整列：App 在背景被收掉再回來時才開得回來
    var weightRowKey by rememberSaveable { mutableStateOf<String?>(null) }

    HedgeScaffold(
        title = "避險標的",
        onBack = onBack,
        bottomBar = {
            uiState.symbols?.let { symbols ->
                Surface(tonalElevation = 3.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("避險基礎合計", modifier = Modifier.weight(1f))
                        Text(
                            text = HedgeFormat.money(symbols.baseValue),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    ) { padding ->
        val symbols = uiState.symbols
        when {
            symbols == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            symbols.groups.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                HedgeHint("目前沒有任何持股。先在首頁新增交易，這裡才會出現可以勾選的標的。")
            }

            else -> LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                item {
                    HedgeHint(
                        text = "勾選要計入避險基礎的標的。權重：ETF 填槓桿倍數（0050 = 1、00685L = 2），個股填 beta（例如 0.9）。",
                        modifier = Modifier.padding(16.dp)
                    )
                }
                symbols.groups.forEach { group ->
                    item(key = "header-${group.accountId}") {
                        Text(
                            text = group.accountName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp)
                        )
                    }
                    items(group.rows, key = { it.key }) { row ->
                        HedgeSymbolRowItem(
                            row = row,
                            onIncludedChange = { viewModel.setIncluded(row, it) },
                            onEditWeight = { weightRowKey = row.key },
                            onDelete = { viewModel.deleteConfig(row) }
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }

    uiState.symbols?.groups?.flatMap { it.rows }?.firstOrNull { it.key == weightRowKey }?.let { row ->
        WeightDialog(
            row = row,
            onDismiss = { weightRowKey = null },
            onConfirm = { text, onResult ->
                viewModel.setWeight(row, text) { error ->
                    onResult(error)
                    if (error == null) weightRowKey = null
                }
            }
        )
    }
}

private val HedgeSymbolRow.key: String get() = "$accountId-$symbol"

@Composable
private fun HedgeSymbolRowItem(
    row: HedgeSymbolRow,
    onIncludedChange: (Boolean) -> Unit,
    onEditWeight: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (row.hasHolding && row.isHedgeCurrency) 1f else 0.5f)
            .padding(start = 4.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = row.includeInExposure,
            onCheckedChange = onIncludedChange,
            enabled = row.hasHolding && row.isHedgeCurrency
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (row.name.isBlank()) row.symbol else "${row.symbol} ${row.name}",
                style = MaterialTheme.typography.bodyLarge
            )
            if (row.hasHolding) {
                HedgeHint("${HedgeFormat.shares(row.shares)} 股 × ${HedgeFormat.spotPrice(row.price)}")
            } else {
                HedgeHint("已無持股")
            }
            if (!row.isHedgeCurrency) {
                // 沒有匯率資料，不能把外幣金額當成新台幣加總
                HedgeHint("${row.currency} 帳戶，不計入避險基礎")
            }
        }
        if (row.hasHolding) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "權重 ${HedgeFormat.weight(row.weightTimes100)}",
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clickable(onClick = onEditWeight)
                        .padding(vertical = 4.dp, horizontal = 8.dp)
                )
                HedgeHint(
                    text = if (row.isHedgeCurrency) {
                        "加權市值 ${HedgeFormat.money(row.weightedValue)}"
                    } else {
                        "加權市值 ${row.currency} ${HedgeFormat.money(row.weightedValue)}"
                    },
                    modifier = Modifier.padding(horizontal = 8.dp)
                )
            }
        } else {
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "刪除設定")
            }
        }
    }
}

@Composable
private fun WeightDialog(
    row: HedgeSymbolRow,
    onDismiss: () -> Unit,
    onConfirm: (text: String, onResult: (String?) -> Unit) -> Unit
) {
    var text by rememberSaveable { mutableStateOf(HedgeFormat.weight(row.weightTimes100)) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var discardReason by remember { mutableStateOf<String?>(null) }

    // 雜項 15：按返回或「完成」都先儲存（2026-12-23 起點外面不會關）；成功由呼叫端關閉對話框，不合法時問「放棄修改？」
    val saveAndClose: () -> Unit = {
        onConfirm(text) { result ->
            if (result != null) {
                error = result
                discardReason = result
            }
        }
    }

    discardReason?.let { reason ->
        DiscardChangesDialog(
            reason = reason,
            onDiscard = {
                discardReason = null
                onDismiss()
            },
            onStay = { discardReason = null }
        )
    }

    AlertDialog(
        onDismissRequest = saveAndClose,
        properties = InputDialogProperties,
        title = { Text("${row.symbol} 的權重") },
        text = {
            Column {
                HedgeNumberField(
                    value = text,
                    onValueChange = { text = it; error = null },
                    label = "權重（0.01–9.99）",
                    decimal = true
                )
                error?.let { HedgeHint(it, isError = true) }
                AutoSaveNote(text = "關閉時自動儲存")
            }
        },
        confirmButton = {
            TextButton(onClick = saveAndClose) { Text("完成") }
        }
    )
}
