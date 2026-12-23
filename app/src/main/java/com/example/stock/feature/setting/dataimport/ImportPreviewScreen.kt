package com.example.stock.feature.setting.dataimport

import android.content.ClipData
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import com.example.stock.core.ui.component.SelectChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.dataimport.ImportFormat
import com.example.stock.core.domain.dataimport.ImportSymbolSummary
import com.example.stock.core.domain.dataimport.ImportedRow
import com.example.stock.core.ui.component.toCurrencyString
import com.example.stock.core.ui.theme.Pink40
import kotlinx.coroutines.launch

/**
 * 預覽匯入（卡 2a）：從其他記帳 App 轉入。
 * 建議一次只轉一檔股票的全部交易，匯入前和舊 App 對照「匯入後」的持股與損益。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportPreviewScreen(
    onBack: () -> Unit,
    onImported: () -> Unit,
    viewModel: ImportPreviewViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()

    val fileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { viewModel.loadFile(context.contentResolver, it) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("從其他 App 轉入") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        },
        bottomBar = {
            if (uiState.rows.isNotEmpty()) {
                Surface(tonalElevation = 3.dp) {
                    Button(
                        onClick = {
                            viewModel.commit { count ->
                                Toast.makeText(context, "已匯入 $count 筆", Toast.LENGTH_LONG).show()
                                onImported()
                            }
                        },
                        enabled = uiState.canImport,
                        modifier = Modifier.fillMaxWidth().padding(16.dp)
                    ) {
                        val skipped = uiState.rows.size - uiState.importCount
                        Text(
                            if (skipped > 0) "匯入 ${uiState.importCount} 筆（略過 $skipped 筆）" else "匯入 ${uiState.importCount} 筆"
                        )
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                Text(
                    text = "一次轉一檔股票的全部交易：把截圖和 AI 指令丟給 Gemini 或 Claude，存成 CSV 後選擇檔案。" +
                        "匯入前請對照下方「匯入後」的數字和舊 App 是否一致。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                clipboard.setClipEntry(ClipData.newPlainText("AI_PROMPT", ImportFormat.AI_PROMPT).toClipEntry())
                            }
                            Toast.makeText(context, "已複製 AI 指令", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("複製 AI 指令") }
                    Button(onClick = { fileLauncher.launch("text/*") }, modifier = Modifier.weight(1f)) {
                        Text("選擇 CSV 檔")
                    }
                }
            }

            item {
                Text("匯入到哪個帳戶", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    uiState.accounts.forEach { account ->
                        SelectChip(
                            selected = account.id == uiState.selectedAccountId,
                            onClick = { viewModel.selectAccount(account.id) },
                            label = { Text(account.name) }
                        )
                    }
                }
            }

            if (uiState.isLoading) {
                item { CircularProgressIndicator() }
            }
            uiState.loadError?.let { error ->
                item { Text(error, color = MaterialTheme.colorScheme.error) }
            }

            if (uiState.rows.isNotEmpty()) {
                item {
                    Text(
                        text = "成功 ${uiState.validRows.size} 筆／錯誤 ${uiState.errorCount} 筆／疑似重複 ${uiState.duplicateLines.size} 筆",
                        style = MaterialTheme.typography.titleSmall
                    )
                    uiState.fileName?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (uiState.summaries.isNotEmpty()) {
                    item {
                        Text("匯入後（含這個帳戶既有的交易）", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    items(uiState.summaries, key = { "summary-${it.symbol}" }) { summary -> SummaryCard(summary) }
                }
                item {
                    Text("逐筆明細（取消勾選就不匯入）", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                }
                items(uiState.rows, key = { "row-${it.lineNumber}" }) { row ->
                    RowItem(
                        row = row,
                        included = row.lineNumber !in uiState.excludedLines,
                        isDuplicate = row.lineNumber in uiState.duplicateLines,
                        onToggle = { viewModel.toggleRow(row.lineNumber) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(summary: ImportSymbolSummary) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("${summary.symbol} ${summary.name}（匯入 ${summary.importedCount} 筆）", fontWeight = FontWeight.Bold)
            LabelValue("持股", "${summary.shares.toCurrencyString()} 股")
            LabelValue("平均成本", summary.avgCost.toCurrencyString(2))
            LabelValue("總成本", summary.totalCost.toCurrencyString())
            LabelValue("已實現損益", summary.realizedProfit.toCurrencyString())
            LabelValue("累計股息", summary.dividendAmount.toCurrencyString())
        }
    }
}

@Composable
private fun RowItem(row: ImportedRow, included: Boolean, isDuplicate: Boolean, onToggle: () -> Unit) {
    val containerColor = when {
        row is ImportedRow.Invalid -> MaterialTheme.colorScheme.errorContainer
        !included -> MaterialTheme.colorScheme.surfaceVariant
        else -> MaterialTheme.colorScheme.surface
    }
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = containerColor)) {
        Row(modifier = Modifier.padding(end = 12.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            when (row) {
                is ImportedRow.Valid -> {
                    Checkbox(checked = included, onCheckedChange = { onToggle() })
                    Column(modifier = Modifier.weight(1f)) {
                        val item = row.item
                        Text("第 ${row.lineNumber} 行　${item.date}　${item.type.label}　${item.symbol} ${item.name}")
                        Text(
                            text = "${item.shares} 股 × ${item.price}　手續費 ${item.fee.toCurrencyString()}" +
                                (if (item.tax > 0) "　稅 ${item.tax.toCurrencyString()}" else "") +
                                "　總額 ${item.total.toCurrencyString()}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        // 說明手續費與稅怎麼來的：只是提示，不是錯誤
                        val notes = buildList {
                            if (row.feeFromTotal) add("手續費由總額反推")
                            if (row.taxFromTotal) add("稅依規則從總額拆出")
                            if (row.feeEstimated) add("手續費依設定補算")
                            if (row.taxEstimated) add("稅依規則補算")
                        }
                        if (notes.isNotEmpty()) {
                            Text(notes.joinToString("、"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isDuplicate) {
                            Text("疑似重複（預設不匯入）", style = MaterialTheme.typography.bodySmall, color = Pink40) // 提醒色，不跟主題
                        }
                    }
                }

                is ImportedRow.Invalid -> {
                    Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                        Text("第 ${row.lineNumber} 行：${row.reason}", color = MaterialTheme.colorScheme.onErrorContainer)
                        Text(row.rawLine, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
        }
    }
}

@Composable
private fun LabelValue(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}
