package com.example.stock.feature.setting

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.stock.core.domain.model.Account
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.core.util.AssetBackfillState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountManagementScreen(
    onBack: () -> Unit,
    viewModel: AccountManagementViewModel = hiltViewModel()
) {
    val accounts by viewModel.accounts.collectAsState()
    val currentAccountId by viewModel.currentAccountId.collectAsState()
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var accountIdToEdit by rememberSaveable { mutableStateOf<Long?>(null) }
    var accountToDelete by remember { mutableStateOf<Account?>(null) }
    var accountToClearHistory by remember { mutableStateOf<Account?>(null) }
    val backfillState by viewModel.backfillState.collectAsState()
    val backfillPrompt by viewModel.backfillPrompt.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("帳戶管理") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { showAddDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = "新增帳戶")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(modifier = Modifier.padding(padding).fillMaxSize()) {
            item {
                AssetBackfillStatus(state = backfillState, onCancel = viewModel::cancelBackfill)
            }
            items(accounts) { account ->
                AccountItem(
                    account = account,
                    isSelected = account.id == currentAccountId,
                    onSelect = { viewModel.selectAccount(account.id) },
                    onEdit = { accountIdToEdit = account.id },
                    onClearHistory = { accountToClearHistory = account },
                    onDelete = { 
                        // 先開啟確認對話框
                        accountToDelete = account 
                    }
                )
            }
        }
    }

    accountToDelete?.let { account ->
        AlertDialog(
            onDismissRequest = { accountToDelete = null },
            title = { Text("確認刪除帳戶") },
            text = { Text("確定要刪除「${account.name}」嗎？這將會連同該帳戶下的所有交易紀錄一併刪除，且無法復原。") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteAccount(account)
                        accountToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("確定刪除")
                }
            },
            dismissButton = {
                TextButton(onClick = { accountToDelete = null }) {
                    Text("取消")
                }
            }
        )
    }

    accountToClearHistory?.let { account ->
        AlertDialog(
            onDismissRequest = { accountToClearHistory = null },
            title = { Text("清除資產走勢紀錄") },
            text = {
                Text(
                    "確定要清除「${account.name}」的全部資產走勢紀錄嗎？無法復原。\n" +
                        "交易紀錄不受影響；首頁開著時會重新記錄今天，過去的日子之後會用歷史收盤補回。"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAssetHistory(account)
                        accountToClearHistory = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("確定清除")
                }
            },
            dismissButton = {
                TextButton(onClick = { accountToClearHistory = null }) {
                    Text("取消")
                }
            }
        )
    }

    backfillPrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = viewModel::dismissBackfillPrompt,
            title = { Text("立即補回資產走勢？") },
            text = {
                Text(
                    "用歷史收盤補回「${prompt.account.name}」的每日總資產，約 ${prompt.days} 天、約 ${prompt.megabytes} MB，" +
                        "建議連 Wi-Fi。離開這頁也會繼續，可以隨時取消。\n" +
                        "不補的話，晚上的定期工作每天會補 60 天。"
                )
            },
            confirmButton = {
                Button(onClick = { viewModel.startBackfill(prompt.account) }) {
                    Text("立即補回")
                }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismissBackfillPrompt) {
                    Text("之後再說")
                }
            }
        )
    }

    if (showAddDialog) {
        AccountEditDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, currency, initialBalance, isCashManagementEnabled ->
                viewModel.addAccount(name, currency, initialBalance, isCashManagementEnabled)
                showAddDialog = false
            }
        )
    }

    accounts.firstOrNull { it.id == accountIdToEdit }?.let { account ->
        AccountEditDialog(
            account = account,
            onDismiss = { accountIdToEdit = null },
            onConfirm = { name, currency, initialBalance, isCashManagementEnabled ->
                viewModel.updateAccount(account.copy(
                    name = name, 
                    currency = currency, 
                    initialBalance = initialBalance,
                    isCashManagementEnabled = isCashManagementEnabled
                ))
                accountIdToEdit = null
            }
        )
    }
}

@Composable
fun AccountItem(
    account: Account,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onClearHistory: () -> Unit,
    onDelete: () -> Unit
) {
    ListItem(
        modifier = Modifier.clickable { onSelect() },
        headlineContent = { Text(account.name) },
        supportingContent = { Text("${account.currency} - 初始餘額: ${account.initialBalance}") },
        leadingContent = {
            if (isSelected) {
                Icon(Icons.Default.Check, contentDescription = "目前選中", tint = MaterialTheme.colorScheme.primary)
            } else {
                Spacer(modifier = Modifier.size(24.dp))
            }
        },
        trailingContent = {
            Row {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Edit, contentDescription = "編輯")
                }
                IconButton(onClick = onClearHistory) {
                    Icon(Icons.Default.Timeline, contentDescription = "清除資產走勢紀錄")
                }
                if (account.id != 1L) { // 不允許刪除預設帳戶
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "刪除", tint = Color.Red)
                    }
                }
            }
        }
    )
    HorizontalDivider()
}

@Composable
fun AccountEditDialog(
    account: Account? = null,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Double, Boolean) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(account?.name ?: "") }
    var currency by rememberSaveable { mutableStateOf(account?.currency ?: "TWD") }
    var initialBalance by rememberSaveable { mutableStateOf(account?.initialBalance?.toString() ?: "0.0") }
    var isCashManagementEnabled by rememberSaveable { mutableStateOf(account?.isCashManagementEnabled ?: false) }

    InputDialog(
        onDismiss = onDismiss,
        input = listOf(name, currency, initialBalance, isCashManagementEnabled),
        title = { Text(if (account == null) "新增帳戶" else "編輯帳戶") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("帳戶名稱") },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
                OutlinedTextField(
                    value = currency,
                    onValueChange = { currency = it },
                    label = { Text("幣別 (TWD, USD...)") },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
                OutlinedTextField(
                    value = initialBalance,
                    onValueChange = { initialBalance = it },
                    label = { Text("初始餘額") },
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = isCashManagementEnabled,
                        onCheckedChange = { isCashManagementEnabled = it }
                    )
                    Text("啟用現金管理", modifier = Modifier.padding(start = 8.dp))
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, currency, initialBalance.toDoubleOrNull() ?: 0.0, isCashManagementEnabled) }) {
                Text("確定")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

/** 清除走勢後立即補回的進度列（卡 A3）；沒有在補時不佔空間 */
@Composable
private fun AssetBackfillStatus(state: AssetBackfillState, onCancel: () -> Unit) {
    val text = when (state) {
        AssetBackfillState.Idle -> return
        AssetBackfillState.Waiting -> "資產走勢：等待網路後開始補回…"
        is AssetBackfillState.Running ->
            if (state.total == 0) "資產走勢：準備補回…" else "資產走勢補回中 ${state.done} / ${state.total} 天"
        is AssetBackfillState.Finished -> "資產走勢已補回 ${state.written} 天"
        AssetBackfillState.Failed -> "資產走勢補回失敗，已補的會保留，晚上會再接著補"
    }
    val inProgress = state is AssetBackfillState.Waiting || state is AssetBackfillState.Running
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            if (inProgress) {
                TextButton(onClick = onCancel) { Text("取消") }
            }
        }
        if (state is AssetBackfillState.Running && state.total > 0) {
            LinearProgressIndicator(
                progress = { state.done.toFloat() / state.total },
                modifier = Modifier.fillMaxWidth()
            )
        } else if (inProgress) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
    HorizontalDivider()
}
