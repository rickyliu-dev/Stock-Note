package com.example.stock.feature.swing.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.swing.model.SwingDebtStatus
import com.example.stock.core.ui.component.LocalDateSaver
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.feature.swing.common.SwingDateField
import com.example.stock.feature.swing.common.SwingFormat
import com.example.stock.feature.swing.common.SwingHint
import com.example.stock.feature.swing.common.SwingNumberField
import kotlinx.datetime.LocalDate

/**
 * 記一筆償還欠帳（雜項 28）：預設同時在核心新增一筆出金；
 * 核心已經記過那筆出金時改選「用核心已有的出金」，就不會多記一筆。
 */
@Composable
fun SwingDebtRepaymentDialog(
    status: SwingDebtStatus,
    initialDate: LocalDate,
    onRecordNew: (date: LocalDate, amountText: String, onResult: (String?) -> Unit) -> Unit,
    onLinkExisting: (transactionId: Long, onResult: (String?) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var useExisting by rememberSaveable { mutableStateOf(false) }
    var date by rememberSaveable(stateSaver = LocalDateSaver) { mutableStateOf(initialDate) }
    var amountText by rememberSaveable { mutableStateOf(status.outstandingDebt.takeIf { it > 0L }?.toString().orEmpty()) }
    var selectedId by rememberSaveable { mutableStateOf(status.linkableWithdrawals.firstOrNull()?.transactionId) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val onResult: (String?) -> Unit = { result -> if (result == null) onDismiss() else error = result }

    InputDialog(
        onDismiss = onDismiss,
        input = listOf(useExisting, date, amountText, selectedId),
        title = { Text("償還欠帳") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SwingHint(
                    "目前欠帳 ${SwingFormat.money(status.outstandingDebt)}。金額會從下一次結算的前季欠帳 E 扣掉，" +
                        "不算進當季新投入資金 C；不限金額，多還的部分從之後的分紅先扣回來。"
                )
                if (status.linkableWithdrawals.isNotEmpty()) {
                    ChoiceRow("在核心新增一筆出金", selected = !useExisting) { useExisting = false }
                    ChoiceRow("用核心已經記過的出金", selected = useExisting) { useExisting = true }
                }
                if (useExisting) {
                    status.linkableWithdrawals.forEach { flow ->
                        ChoiceRow(
                            "${flow.date}　出金 ${SwingFormat.money(flow.amount)}",
                            selected = selectedId == flow.transactionId
                        ) { selectedId = flow.transactionId }
                    }
                } else {
                    SwingDateField(label = "日期", date = date, onDateChange = { date = it })
                    SwingNumberField(amountText, { amountText = it }, "償還金額")
                }
                error?.let { SwingHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                error = null
                if (useExisting) {
                    selectedId?.let { onLinkExisting(it, onResult) } ?: run { error = "請選一筆出金" }
                } else {
                    onRecordNew(date, amountText, onResult)
                }
            }) { Text("儲存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun ChoiceRow(text: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(text)
    }
}
