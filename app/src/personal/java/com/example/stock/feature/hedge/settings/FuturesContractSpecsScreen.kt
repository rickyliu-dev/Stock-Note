package com.example.stock.feature.hedge.settings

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.feature.hedge.common.HedgeConfirmDialog
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeNumberField
import com.example.stock.feature.hedge.common.HedgeScaffold
import kotlinx.coroutines.launch

/**
 * 契約設定頁（避險功能架構 5.2、8.4）：編輯每口原始保證金與契約乘數。
 */
@Composable
fun FuturesContractSpecsScreen(
    onBack: () -> Unit,
    viewModel: FuturesContractSpecsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var specToEdit by remember { mutableStateOf<FuturesContractSpec?>(null) }
    var specToDelete by remember { mutableStateOf<FuturesContractSpec?>(null) }

    HedgeScaffold(title = "契約設定", onBack = onBack, snackbarHostState = snackbarHostState) { padding ->
        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@HedgeScaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                HedgeHint("每口原始保證金由期交所公告、會調整，請手動更新。維持率紀錄的「原始保證金合計」會用它帶入預設值。")
            }
            items(uiState.specs, key = { it.code }) { spec ->
                ContractSpecCard(
                    spec = spec,
                    onEdit = { specToEdit = spec },
                    onDelete = { specToDelete = spec }
                )
            }
        }
    }

    specToEdit?.let { spec ->
        ContractSpecDialog(
            spec = spec,
            onDismiss = { specToEdit = null },
            onConfirm = { multiplierText, marginText, quoteCodeText, onResult ->
                viewModel.save(spec, multiplierText, marginText, quoteCodeText) { error ->
                    onResult(error)
                    if (error == null) specToEdit = null
                }
            }
        )
    }

    specToDelete?.let { spec ->
        HedgeConfirmDialog(
            title = "刪除契約「${spec.code}」？",
            message = "還有部位使用這個契約時不能刪除。",
            onConfirm = {
                viewModel.delete(spec.code) { error ->
                    if (error != null) scope.launch { snackbarHostState.showSnackbar(error) }
                }
                specToDelete = null
            },
            onDismiss = { specToDelete = null }
        )
    }
}

@Composable
private fun ContractSpecCard(spec: FuturesContractSpec, onEdit: () -> Unit, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "${spec.code}　${spec.displayName}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            HedgeLabelValue("契約乘數", HedgeFormat.money(spec.multiplier))
            if (spec.originalMarginPerLot > 0L) {
                HedgeLabelValue("每口原始保證金", HedgeFormat.money(spec.originalMarginPerLot))
            } else {
                HedgeLabelValue("每口原始保證金", "尚未輸入", valueColor = MaterialTheme.colorScheme.error)
            }
            HedgeLabelValue("自動抓期交所價格", spec.quoteCode?.let { "代碼 $it" } ?: "不抓")
            HedgeLabelValue("抓不到時", spec.proxySymbol?.let { "用 $it 報價概估" } ?: "用進場價")
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onEdit) { Text("編輯") }
                TextButton(onClick = onDelete) { Text("刪除", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun ContractSpecDialog(
    spec: FuturesContractSpec,
    onDismiss: () -> Unit,
    onConfirm: (multiplierText: String, marginText: String, quoteCodeText: String, onResult: (String?) -> Unit) -> Unit
) {
    var multiplierText by remember { mutableStateOf(spec.multiplier.toString()) }
    var marginText by remember {
        mutableStateOf(if (spec.originalMarginPerLot > 0L) spec.originalMarginPerLot.toString() else "")
    }
    var quoteCodeText by remember { mutableStateOf(spec.quoteCode.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${spec.code}　${spec.displayName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HedgeNumberField(
                    value = marginText,
                    onValueChange = { marginText = it; error = null },
                    label = "每口原始保證金（元）"
                )
                HedgeNumberField(
                    value = multiplierText,
                    onValueChange = { multiplierText = it; error = null },
                    label = "契約乘數",
                    supportingText = "每 1 元（或 1 點）價格對應的金額。改了會影響所有這個契約的名目與損益"
                )
                OutlinedTextField(
                    value = quoteCodeText,
                    onValueChange = { quoteCodeText = it; error = null },
                    label = { Text("期交所代碼") },
                    supportingText = { Text("期交所日行情裡的契約代碼（例如 TX、SRF）；空白代表不自動抓") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(multiplierText, marginText, quoteCodeText) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
