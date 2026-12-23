package com.example.stock.feature.hedge.transfers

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.FuturesCashTransferRow
import com.example.stock.core.domain.hedge.model.MarginPrefill
import com.example.stock.core.ui.component.jsonSaver
import com.example.stock.feature.hedge.common.HedgeConfirmDialog
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeScaffold

/**
 * 期貨出入金頁（卡 56，架構 8.x）：清單、新增、點一筆修改或刪除。
 * 每一筆都和核心現金帳戶的入金／出金成對；刪除會一起刪核心那筆。推估權益數與對帳留給卡 42。
 */
@Composable
fun FuturesCashTransfersScreen(
    onBack: () -> Unit,
    viewModel: FuturesCashTransfersViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }
    var addDefaultAccount by rememberSaveable { mutableStateOf<Long?>(null) }
    // 記 id 不記整筆：App 在背景被收掉再回來時，修改中的對話框才開得回來
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmDelete by remember { mutableStateOf<FuturesCashTransferRow?>(null) }
    var prefill by rememberSaveable(stateSaver = jsonSaver<MarginPrefill?>()) { mutableStateOf<MarginPrefill?>(null) }

    HedgeScaffold(
        title = "期貨出入金",
        onBack = onBack,
        floatingActionButton = {
            FloatingActionButton(onClick = {
                viewModel.loadDefaultAccount { id ->
                    addDefaultAccount = id
                    adding = true
                }
            }) {
                Icon(Icons.Default.Add, contentDescription = "新增出入金")
            }
        }
    ) { padding ->
        val rows = uiState.rows
        when {
            rows == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            rows.isEmpty() -> Box(Modifier.fillMaxSize().padding(padding).padding(16.dp), contentAlignment = Alignment.Center) {
                HedgeHint("還沒有期貨出入金紀錄。可以從週檢視頁維持率區的「記錄出金／記錄補回」，或按右下角新增。")
            }

            else -> LazyColumn(modifier = Modifier.fillMaxSize().padding(padding)) {
                item { RewardBalanceHeader(uiState.rewardBalance, uiState.rewardPct) }
                item {
                    HedgeHint(
                        "每一筆都和現金帳戶的入金／出金成對記錄；點一筆可以修改或刪除（現金帳戶那筆會一起改、一起刪）。",
                        modifier = Modifier.padding(16.dp)
                    )
                }
                // 底部留白，最後一筆不被新增鈕擋住
                items(rows, key = { it.transfer.id }) { row ->
                    TransferRowItem(row = row, onClick = { editingId = row.transfer.id })
                    HorizontalDivider()
                }
                item { Box(Modifier.padding(40.dp)) }
            }
        }
    }

    if (adding) {
        FuturesCashTransferDialog(
            title = "新增期貨出入金",
            accounts = uiState.accounts,
            initialDate = viewModel.today(),
            initialDirection = FuturesCashTransferDirection.WITHDRAW,
            initialAmount = null,
            initialAccountId = addDefaultAccount,
            initialNote = "",
            directionEditable = true,
            rewardPct = uiState.rewardPct,
            initialShortProfit = true,
            onDismiss = { adding = false },
            onConfirm = { date, direction, amountText, accountId, note, isShortProfit, onResult ->
                viewModel.record(date, direction, amountText, accountId, note, isShortProfit, onResult) { newPrefill ->
                    adding = false
                    prefill = newPrefill
                }
            }
        )
    }

    uiState.rows?.firstOrNull { it.transfer.id == editingId }?.let { row ->
        val transfer = row.transfer
        FuturesCashTransferDialog(
            title = "修改期貨出入金",
            accounts = uiState.accounts,
            initialDate = transfer.date,
            initialDirection = transfer.direction,
            initialAmount = transfer.amount,
            initialAccountId = transfer.cashAccountId,
            initialNote = transfer.note,
            directionEditable = false,
            // 舊紀錄照記錄當時的 X（規則改 X 不溯及既往），和存檔用的一樣
            rewardPct = transfer.rewardPct?.takeIf { transfer.isShortProfit } ?: uiState.rewardPct,
            initialShortProfit = transfer.isShortProfit,
            hasCashLeg = transfer.hasCashLeg,
            onDismiss = { editingId = null },
            onDelete = { confirmDelete = row },
            onConfirm = { date, _, amountText, accountId, note, isShortProfit, onResult ->
                viewModel.update(transfer.id, date, amountText, accountId, note, isShortProfit) { error ->
                    onResult(error)
                    if (error == null) editingId = null
                }
            }
        )
    }

    confirmDelete?.let { row ->
        HedgeConfirmDialog(
            title = "刪除這筆出入金？",
            message = "${row.transfer.date} ${row.transfer.direction.label} ${HedgeFormat.money(row.transfer.amount)}。" +
                (
                    when {
                        !row.transfer.hasCashLeg -> ""
                        row.isCoreTransactionMissing -> "現金帳戶那筆已經不存在。"
                        else -> "現金帳戶那筆也會一起刪除。"
                    }
                    ) +
                (row.linkedOptionKind?.let { "連動的收租「${it.label}」那筆也會一起刪除。" } ?: ""),
            onConfirm = {
                viewModel.delete(row.transfer.id)
                confirmDelete = null
                editingId = null
            },
            onDismiss = { confirmDelete = null }
        )
    }

    prefill?.let { current ->
        TransferMarginPrefillDialog(
            prefill = current,
            onDismiss = { prefill = null },
            onConfirm = { date, equityText, marginText, note, onResult ->
                viewModel.addMargin(date, equityText, marginText, note) { error ->
                    onResult(error)
                    if (error == null) prefill = null
                }
            }
        )
    }
}

/** 獎勵帳戶餘額（說明書 v0.11）：只能花、還沒指定用途，不算進備用金池與可買現貨 */
@Composable
private fun RewardBalanceHeader(balance: Long, rewardPct: Long) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("獎勵帳戶餘額", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(HedgeFormat.money(balance), style = MaterialTheme.typography.titleMedium)
        }
        HedgeHint("空單取利出金的 $rewardPct% 自動進這裡，只能花，不算進備用金池和可買現貨。")
    }
    HorizontalDivider()
}

@Composable
private fun TransferRowItem(row: FuturesCashTransferRow, onClick: () -> Unit) {
    val transfer = row.transfer
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${transfer.date}　${transfer.direction.label}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(HedgeFormat.money(transfer.amount), style = MaterialTheme.typography.titleMedium)
        }
        if (transfer.isShortProfit) {
            HedgeHint("空單取利：獎勵帳戶 ${HedgeFormat.money(transfer.rewardAmount)}，回現金帳戶 ${HedgeFormat.money(transfer.cashAmount)}")
        }
        if (transfer.hasCashLeg) {
            Text(
                text = row.accountName ?: "帳戶已刪除",
                style = MaterialTheme.typography.bodyMedium,
                color = if (row.isAccountDeleted) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            // 2026-12-16：收租可花／撥捐款連動的出金只記期貨這邊，錢自己提領、在記帳軟體轉帳
            Text(
                text = "只記期貨出金，沒有記進現金帳戶",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (transfer.note.isNotBlank()) HedgeHint(transfer.note)
        if (row.isCoreTransactionMissing) HedgeHint("核心交易已不存在（現金帳戶那筆已被刪除）", isError = true)
        row.linkedOptionKind?.let { HedgeHint("連動收租「${it.label}」：改日期或金額時那筆跟著改，刪除時一起刪") }
    }
}
