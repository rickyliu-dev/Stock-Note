package com.example.stock.feature.hedge.futures

import androidx.compose.foundation.horizontalScroll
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
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField
import kotlinx.datetime.LocalDate

// 期貨部位頁用到的對話框。這個檔只有 Composable 函式，沒有類別。

/** 新增／編輯部位。已平倉的部位會多顯示出場欄位 */
@Composable
internal fun FuturesPositionDialog(
    initial: FuturesPositionForm,
    specs: List<FuturesContractSpec>,
    onDismiss: () -> Unit,
    onConfirm: (form: FuturesPositionForm, onResult: (String?) -> Unit) -> Unit
) {
    var form by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<String?>(null) }

    fun update(newForm: FuturesPositionForm) {
        form = newForm
        error = null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.editingId == null) "新增期貨部位" else "編輯期貨部位") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    specs.forEach { spec ->
                        FilterChip(
                            selected = form.contractCode == spec.code,
                            onClick = { update(form.copy(contractCode = spec.code)) },
                            label = { Text("${spec.code} ${spec.displayName}") }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = form.side == FuturesSide.SHORT,
                        onClick = { update(form.copy(side = FuturesSide.SHORT)) },
                        label = { Text("空單") }
                    )
                    FilterChip(
                        selected = form.side == FuturesSide.LONG,
                        onClick = { update(form.copy(side = FuturesSide.LONG)) },
                        label = { Text("多單") }
                    )
                }
                HedgeNumberField(
                    value = form.contractMonth,
                    onValueChange = { update(form.copy(contractMonth = it)) },
                    label = "契約月份（yyyyMM）",
                    supportingText = "例如 202612"
                )
                HedgeNumberField(
                    value = form.lotsText,
                    onValueChange = { update(form.copy(lotsText = it)) },
                    label = "口數"
                )
                HedgeDateField(
                    label = "進場日",
                    date = form.openDate,
                    onDateChange = { update(form.copy(openDate = it)) }
                )
                HedgeNumberField(
                    value = form.openPriceText,
                    onValueChange = { update(form.copy(openPriceText = it)) },
                    label = "進場價",
                    decimal = true
                )
                HedgeNumberField(
                    value = form.openFeeText,
                    onValueChange = { update(form.copy(openFeeText = it)) },
                    label = "進場手續費＋稅（元）",
                    supportingText = "以對帳單為準，沒填當作 0"
                )
                if (form.isClosed) {
                    HedgeDateField(
                        label = "出場日",
                        date = form.closeDate ?: form.openDate,
                        onDateChange = { update(form.copy(closeDate = it)) }
                    )
                    HedgeNumberField(
                        value = form.closePriceText,
                        onValueChange = { update(form.copy(closePriceText = it)) },
                        label = "出場價",
                        decimal = true
                    )
                    HedgeNumberField(
                        value = form.closeFeeText,
                        onValueChange = { update(form.copy(closeFeeText = it)) },
                        label = "出場手續費＋稅（元）"
                    )
                }
                OutlinedTextField(
                    value = form.note,
                    onValueChange = { update(form.copy(note = it)) },
                    label = { Text("備註") },
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(form) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/** 平倉：可以只平一部分口數（會拆成兩列） */
@Composable
internal fun ClosePositionDialog(
    position: FuturesPosition,
    today: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (lotsText: String, date: LocalDate, priceText: String, feeText: String, onResult: (String?) -> Unit) -> Unit
) {
    var lotsText by remember { mutableStateOf(position.lots.toString()) }
    // 預設今天；但不可以早於進場日
    var date by remember { mutableStateOf(if (today < position.openDate) position.openDate else today) }
    var priceText by remember { mutableStateOf("") }
    var feeText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("平倉 ${position.contractCode} ${HedgeFormat.contractMonth(position.contractMonth)}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HedgeHint("未平倉 ${position.lots} 口。只平一部分時，這筆會拆成「已平倉」與「剩下」兩列，進場手續費稅依口數比例分攤。")
                HedgeNumberField(
                    value = lotsText,
                    onValueChange = { lotsText = it; error = null },
                    label = "平倉口數"
                )
                HedgeDateField(label = "出場日", date = date, onDateChange = { date = it; error = null })
                HedgeNumberField(
                    value = priceText,
                    onValueChange = { priceText = it; error = null },
                    label = "出場價",
                    decimal = true
                )
                HedgeNumberField(
                    value = feeText,
                    onValueChange = { feeText = it; error = null },
                    label = "出場手續費＋稅（元）",
                    supportingText = "以對帳單為準，沒填當作 0"
                )
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(lotsText, date, priceText, feeText) { error = it } }) { Text("平倉") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/** 輸入某個「契約＋月份」的手動現價；同月份的多筆部位共用 */
@Composable
internal fun ManualPriceDialog(
    contractCode: String,
    contractMonth: String,
    currentPriceTimes100: Long?,
    onDismiss: () -> Unit,
    onClear: () -> Unit,
    onConfirm: (priceText: String, onResult: (String?) -> Unit) -> Unit
) {
    var priceText by remember {
        mutableStateOf(currentPriceTimes100?.let { HedgeFormat.price(it).replace(",", "") }.orEmpty())
    }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$contractCode ${HedgeFormat.contractMonth(contractMonth)} 現價") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HedgeNumberField(
                    value = priceText,
                    onValueChange = { priceText = it; error = null },
                    label = "手動現價",
                    decimal = true
                )
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(priceText) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            Row {
                if (currentPriceTimes100 != null) {
                    TextButton(onClick = onClear) { Text("清除") }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}
