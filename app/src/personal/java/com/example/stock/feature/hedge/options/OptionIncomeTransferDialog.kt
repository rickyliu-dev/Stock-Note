package com.example.stock.feature.hedge.options

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField
import kotlinx.datetime.LocalDate

/**
 * 記錄一筆收租資金的取利實收、提領或回補（卡 57）。只記錄，不寫核心帳戶。
 *
 * @param initialAmount 預設帶入的欠額（> 0 才帶）
 */
@Composable
fun OptionIncomeTransferDialog(
    today: LocalDate,
    initialKind: OptionIncomeTransferKind,
    initialAmount: Long?,
    onDismiss: () -> Unit,
    onConfirm: (
        date: LocalDate,
        kind: OptionIncomeTransferKind,
        amountText: String,
        note: String,
        onResult: (String?) -> Unit
    ) -> Unit
) {
    var date by remember { mutableStateOf(today) }
    var kind by remember { mutableStateOf(initialKind) }
    var amountText by remember { mutableStateOf(initialAmount?.takeIf { it > 0L }?.toString().orEmpty()) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("記錄取利／提領／回補") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HedgeDateField(label = "日期", date = date, onDateChange = { date = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OptionIncomeTransferKind.entries.forEach { option ->
                        FilterChip(
                            selected = kind == option,
                            onClick = { kind = option; error = null },
                            label = { Text(option.label) }
                        )
                    }
                }
                HedgeHint(
                    if (kind == OptionIncomeTransferKind.TAKE_PROFIT) {
                        "從 00685L 賣現貨取利、用來補 OP 虧損的實收金額。只記在這頁，不會動現金帳戶。"
                    } else {
                        "只記在這頁，不會動現金帳戶。從期貨帳戶出金時，到「期貨出入金」記一筆，不要勾「空單取利出金」。"
                    }
                )
                HedgeNumberField(value = amountText, onValueChange = { amountText = it; error = null }, label = "金額（元）")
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
            TextButton(onClick = { onConfirm(date, kind, amountText, note) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
