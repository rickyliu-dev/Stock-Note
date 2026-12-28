package com.example.stock.feature.hedge.transfers

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import com.example.stock.feature.hedge.common.HedgeConfirmDialog
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeScaffold

/**
 * 期貨出入金頁（卡 56，架構 8.x）：清單（FuturesCashTransferList，照年、月換頁）、新增、點一筆修改或刪除。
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

            else -> FuturesCashTransferList(
                rows = rows,
                grouped = uiState.grouped,
                onGroupedChange = viewModel::setGrouped,
                onClick = { editingId = it.transfer.id },
                modifier = Modifier.fillMaxSize().padding(padding)
            ) {
                Column {
                    RewardBalanceHeader(uiState.rewardBalance, uiState.rewardPct)
                    HedgeHint(
                        "每一筆都和現金帳戶的入金／出金成對記錄；點一筆可以修改或刪除（現金帳戶那筆會一起改、一起刪）。維持率會直接跟著變；日期比上次輸入維持率早的不會，那些已經在你填的數字裡。",
                        modifier = Modifier.padding(16.dp)
                    )
                }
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
                viewModel.record(date, direction, amountText, accountId, note, isShortProfit) { error ->
                    onResult(error)
                    if (error == null) adding = false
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
