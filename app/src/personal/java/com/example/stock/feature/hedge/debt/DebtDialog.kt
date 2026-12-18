package com.example.stock.feature.hedge.debt

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import com.example.stock.core.ui.component.SelectChip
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
import com.example.stock.core.domain.debt.DebtCalculator
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.debt.DebtValidator
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField
import kotlinx.datetime.LocalDate

/**
 * 新增／修改一筆質押或貸款（2026-12-18）。
 *
 * @param typeEditable 新增時可以選質押或貸款；修改時固定
 * @param onDelete 修改時才有：刪除這筆（呼叫端先跳確認）
 */
@Composable
fun DebtDialog(
    title: String,
    initial: DebtForm,
    today: LocalDate,
    typeEditable: Boolean,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onConfirm: (form: DebtForm, onResult: (String?) -> Unit) -> Unit
) {
    var form by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }
    fun update(next: DebtForm) {
        form = next
        error = null
    }
    val isPledge = form.type == DebtType.PLEDGE

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (typeEditable) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DebtType.entries.forEach { option ->
                            SelectChip(
                                selected = form.type == option,
                                onClick = { update(form.copy(type = option)) },
                                label = { Text(option.label) }
                            )
                        }
                    }
                } else {
                    Text(form.type.label, style = MaterialTheme.typography.titleSmall)
                }
                HedgeHint(
                    if (isPledge) {
                        "股票質押：只繳利息，借款金額不會自己變少。還一部分或再借時，直接改借款金額。"
                    } else {
                        "信貸、學貸、親友借款等固定利率的貸款：撥款日之後每月同一天繳一期，剩餘本金照攤還自動算。"
                    }
                )
                OutlinedTextField(
                    value = form.name,
                    onValueChange = { update(form.copy(name = it)) },
                    label = { Text("名稱") },
                    placeholder = { Text(if (isPledge) "例如 元大質押" else "例如 學貸、信貸") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                HedgeNumberField(
                    value = form.principalText,
                    onValueChange = { update(form.copy(principalText = it)) },
                    label = if (isPledge) "目前借款金額（元）" else "原始本金（元）"
                )
                HedgeNumberField(
                    value = form.rateText,
                    onValueChange = { update(form.copy(rateText = it)) },
                    label = "年利率（%）",
                    decimal = true,
                    supportingText = "例如 2.4；不算利息填 0"
                )
                HedgeDateField(
                    label = if (isPledge) "借款日" else "撥款日",
                    date = form.startDate,
                    onDateChange = { update(form.copy(startDate = it)) }
                )
                if (isPledge) {
                    OutlinedTextField(
                        value = form.symbolText,
                        onValueChange = { update(form.copy(symbolText = it)) },
                        label = { Text("質押股票代號（選填）") },
                        placeholder = { Text("例如 0050") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    HedgeNumberField(
                        value = form.sharesText,
                        onValueChange = { update(form.copy(sharesText = it)) },
                        label = "質押股數（選填，1 張 = 1000 股）",
                        supportingText = "代號和股數都填，才算得出維持率"
                    )
                } else {
                    HedgeNumberField(
                        value = form.termText,
                        onValueChange = { update(form.copy(termText = it)) },
                        label = "期數（月，選填）",
                        supportingText = "例如 7 年填 84；沒有約定期數可以留空"
                    )
                    HedgeNumberField(
                        value = form.paymentText,
                        onValueChange = { update(form.copy(paymentText = it)) },
                        label = "月付金（元，選填）",
                        supportingText = "留空就用期數算；和銀行通知單不同時填銀行的數字"
                    )
                }
                OutlinedTextField(
                    value = form.note,
                    onValueChange = { update(form.copy(note = it)) },
                    label = { Text("備註") },
                    modifier = Modifier.fillMaxWidth()
                )
                DebtPreview(form, today)
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(form) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            Row {
                onDelete?.let { TextButton(onClick = it) { Text("刪除") } }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

/** 填到一半就先算給你看，方便和銀行的數字對；還沒填好時不顯示 */
@Composable
private fun DebtPreview(form: DebtForm, today: LocalDate) {
    val record = try {
        DebtValidator.normalize(form.parse())
    } catch (e: IllegalArgumentException) {
        // HedgeInputException 也是 IllegalArgumentException
        null
    } ?: return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        when (record.type) {
            DebtType.PLEDGE -> Text(
                "每月利息約 ${HedgeFormat.money(DebtCalculator.pledgeMonthlyInterest(record))}",
                style = MaterialTheme.typography.bodyMedium
            )
            DebtType.LOAN -> {
                val payment = DebtCalculator.monthlyPayment(record)
                Text(
                    if (payment == null) "沒有期數也沒有月付金：剩餘一直算本金" else "月付金 ${HedgeFormat.money(payment)}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "今天剩餘本金 ${HedgeFormat.money(DebtCalculator.remainingBalance(record, today))}" +
                        "（已繳 ${DebtCalculator.paymentsMade(record, today)} 期）",
                    style = MaterialTheme.typography.bodyMedium
                )
                DebtCalculator.payoffDate(record)?.let {
                    Text("預計 $it 繳完", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
