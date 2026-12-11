package com.example.stock.feature.hedge.transfers

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.HedgeCashAccountRow
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField
import kotlinx.datetime.LocalDate

/**
 * 新增／修改一筆期貨出入金（卡 56）。存檔時核心現金帳戶那筆一起寫入或修改。
 *
 * @param accounts 可以選的現金帳戶（勾選、開現金管理、新台幣）
 * @param directionEditable 新增時可以選方向；從參考動作進來或修改時固定
 * @param onDelete 修改時才有：刪除這筆（呼叫端先跳確認）
 */
@Composable
fun FuturesCashTransferDialog(
    title: String,
    accounts: List<HedgeCashAccountRow>,
    initialDate: LocalDate,
    initialDirection: FuturesCashTransferDirection,
    initialAmount: Long?,
    initialAccountId: Long?,
    initialNote: String,
    directionEditable: Boolean,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onConfirm: (
        date: LocalDate,
        direction: FuturesCashTransferDirection,
        amountText: String,
        accountId: Long?,
        note: String,
        onResult: (String?) -> Unit
    ) -> Unit
) {
    var date by remember { mutableStateOf(initialDate) }
    var direction by remember { mutableStateOf(initialDirection) }
    var amountText by remember { mutableStateOf(initialAmount?.toString().orEmpty()) }
    var accountId by remember { mutableStateOf(initialAccountId) }
    var note by remember { mutableStateOf(initialNote) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HedgeDateField(label = "日期", date = date, onDateChange = { date = it })
                if (directionEditable) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FuturesCashTransferDirection.entries.forEach { option ->
                            FilterChip(
                                selected = direction == option,
                                onClick = { direction = option; error = null },
                                label = { Text(option.label) }
                            )
                        }
                    }
                } else {
                    Text(direction.label, style = MaterialTheme.typography.titleSmall)
                }
                HedgeHint(directionHint(direction))
                HedgeNumberField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = "金額（元）"
                )
                Text("現金帳戶", style = MaterialTheme.typography.labelLarge)
                if (accounts.isEmpty()) {
                    HedgeHint("還沒有勾選參與避險的現金帳戶，請先到「現金帳戶」勾選。", isError = true)
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    accounts.forEach { account ->
                        FilterChip(
                            selected = accountId == account.accountId,
                            onClick = { accountId = account.accountId; error = null },
                            label = { Text(account.name) }
                        )
                    }
                    // 修改舊紀錄時，原帳戶可能已取消勾選或已刪除：照樣顯示，保持原值
                    val current = accountId
                    if (current != null && accounts.none { it.accountId == current }) {
                        FilterChip(selected = true, onClick = {}, label = { Text("原帳戶（已取消勾選或已刪除）") })
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("備註") },
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(date, direction, amountText, accountId, note) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            Row {
                onDelete?.let { TextButton(onClick = it) { Text("刪除") } }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

private fun directionHint(direction: FuturesCashTransferDirection): String = when (direction) {
    FuturesCashTransferDirection.WITHDRAW -> "期貨帳戶出金，現金帳戶會多一筆「入金」。"
    FuturesCashTransferDirection.DEPOSIT -> "從現金帳戶轉入期貨，現金帳戶會多一筆「出金」。"
}
