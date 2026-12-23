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
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.ui.component.AutoSaveNote
import com.example.stock.core.ui.component.dialog.DiscardChangesDialog
import com.example.stock.core.ui.component.dialog.InputDialogProperties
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
    var editingCode by rememberSaveable { mutableStateOf<String?>(null) }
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
                HedgeHint(
                    "每口原始保證金由期交所公告、會調整。有期交所代碼、開著自動更新的契約，在週檢視頁按更新時會一起抓期交所公告的值。" +
                        "維持率紀錄的「原始保證金合計」會用它帶入預設值。"
                )
            }
            items(uiState.specs, key = { it.code }) { spec ->
                ContractSpecCard(
                    spec = spec,
                    onEdit = { editingCode = spec.code },
                    onDelete = { specToDelete = spec }
                )
            }
        }
    }

    uiState.specs.firstOrNull { it.code == editingCode }?.let { spec ->
        ContractSpecDialog(
            spec = spec,
            onDismiss = { editingCode = null },
            onConfirm = { multiplierText, marginText, quoteCodeText, marginAutoUpdate, feeText, taxRateText, onResult ->
                viewModel.save(spec, multiplierText, marginText, quoteCodeText, marginAutoUpdate, feeText, taxRateText) { error ->
                    onResult(error)
                    if (error == null) editingCode = null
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
                val source = spec.marginDate?.let { "期交所 ${it.monthNumber}/${it.dayOfMonth} 公告" } ?: "手動"
                HedgeLabelValue("每口原始保證金", "${HedgeFormat.money(spec.originalMarginPerLot)}（$source）")
            } else {
                HedgeLabelValue("每口原始保證金", "尚未輸入", valueColor = MaterialTheme.colorScheme.error)
            }
            HedgeLabelValue("自動抓期交所價格", spec.quoteCode?.let { "代碼 $it" } ?: "不抓")
            HedgeLabelValue(
                "自動更新原始保證金",
                when {
                    spec.quoteCode == null -> "不更新（沒有期交所代碼）"
                    spec.marginAutoUpdate -> "開"
                    else -> "關（手動）"
                }
            )
            HedgeLabelValue("抓不到時", spec.proxySymbol?.let { "用 $it 報價概估" } ?: "用進場價")
            HedgeLabelValue("每口手續費", if (spec.feePerLot > 0L) HedgeFormat.money(spec.feePerLot) else "未設定（0）")
            HedgeLabelValue("期交稅率", "${HedgeFormat.ppmAsPercent(spec.taxRatePpm)}%")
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
    onConfirm: (
        multiplierText: String,
        marginText: String,
        quoteCodeText: String,
        marginAutoUpdate: Boolean,
        feeText: String,
        taxRateText: String,
        onResult: (String?) -> Unit
    ) -> Unit
) {
    var multiplierText by rememberSaveable { mutableStateOf(spec.multiplier.toString()) }
    var marginText by rememberSaveable {
        mutableStateOf(if (spec.originalMarginPerLot > 0L) spec.originalMarginPerLot.toString() else "")
    }
    var quoteCodeText by rememberSaveable { mutableStateOf(spec.quoteCode.orEmpty()) }
    var marginAutoUpdate by rememberSaveable { mutableStateOf(spec.marginAutoUpdate) }
    var feeText by rememberSaveable { mutableStateOf(if (spec.feePerLot > 0L) spec.feePerLot.toString() else "") }
    var taxRateText by rememberSaveable { mutableStateOf(HedgeFormat.ppmAsPercent(spec.taxRatePpm)) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var discardReason by remember { mutableStateOf<String?>(null) }

    // 雜項 15：按返回或「完成」都先儲存（2026-12-23 起點外面不會關）；成功由呼叫端關閉對話框，不合法時問「放棄修改？」
    val saveAndClose: () -> Unit = {
        onConfirm(multiplierText, marginText, quoteCodeText, marginAutoUpdate, feeText, taxRateText) { result ->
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
        title = { Text("${spec.code}　${spec.displayName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HedgeNumberField(
                    value = marginText,
                    onValueChange = { marginText = it; error = null },
                    label = "每口原始保證金（元）"
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("自動更新原始保證金", modifier = Modifier.weight(1f))
                    Switch(checked = marginAutoUpdate, onCheckedChange = { marginAutoUpdate = it })
                }
                HedgeHint(
                    if (marginAutoUpdate) {
                        "開著時，按更新會改成期交所公告的值，手動改的數字會被蓋掉。期貨商收得比期交所高時請關掉。"
                    } else {
                        "關掉時一律用這裡手動輸入的數字。"
                    }
                )
                HedgeNumberField(
                    value = feeText,
                    onValueChange = { feeText = it; error = null },
                    label = "每口手續費（元）",
                    supportingText = "期貨商給的固定金額，進場、出場各收一次；新增部位與平倉時自動帶入"
                )
                HedgeNumberField(
                    value = taxRateText,
                    onValueChange = { taxRateText = it; error = null },
                    label = "期交稅率（%）",
                    decimal = true,
                    supportingText = "股價指數期貨與股票期貨是十萬分之二，輸入 0.002"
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
                AutoSaveNote(text = "關閉時自動儲存")
            }
        },
        confirmButton = {
            TextButton(onClick = saveAndClose) { Text("完成") }
        }
    )
}
