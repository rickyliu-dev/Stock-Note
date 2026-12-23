package com.example.stock.feature.hedge.options

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import com.example.stock.core.ui.component.LocalDateSaver
import com.example.stock.core.ui.component.SelectChip
import androidx.compose.material3.OutlinedTextField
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
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField
import kotlinx.datetime.LocalDate

/**
 * 記錄一筆收租錢的可花或撥捐款（卡 57）。
 * 買回改用 [OptionBuyBackDialog]：那筆期貨出金要進選的現金帳戶（2026-12-17）。
 *
 * 2026-12-16：「同時記期貨出金」預設勾，存檔時多記一筆同日期、同金額的一般期貨出金（不是空單取利出金），
 * 只記期貨那邊，不記進任何現金帳戶（Ricky：錢自己提領，在記帳軟體轉帳）；兩筆連動，刪一筆另一筆一起刪。
 *
 * @param initialAmount 預設帶入的欠額或今年還差的捐款（> 0 才帶）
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
        withFuturesWithdrawal: Boolean,
        onResult: (String?) -> Unit
    ) -> Unit
) {
    var date by rememberSaveable(stateSaver = LocalDateSaver) { mutableStateOf(today) }
    var kind by rememberSaveable { mutableStateOf(initialKind) }
    var amountText by rememberSaveable { mutableStateOf(initialAmount?.takeIf { it > 0L }?.toString().orEmpty()) }
    var note by rememberSaveable { mutableStateOf("") }
    var withFutures by rememberSaveable { mutableStateOf(true) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    InputDialog(
        onDismiss = onDismiss,
        input = listOf(date, kind, amountText, withFutures, note),
        title = { Text("記錄可花／撥捐款") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HedgeDateField(label = "日期", date = date, onDateChange = { date = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(OptionIncomeTransferKind.SPEND, OptionIncomeTransferKind.DONATE).forEach { option ->
                        SelectChip(
                            selected = kind == option,
                            onClick = { kind = option; error = null },
                            label = { Text(option.label) }
                        )
                    }
                }
                HedgeHint(
                    when (kind) {
                        OptionIncomeTransferKind.SPEND ->
                            "可花不走空單取利的獎勵比例，所以連動的期貨出金是一般出金，不是空單取利出金。"
                        OptionIncomeTransferKind.BUY_BACK ->
                            "買回請用「記錄買回」，會記一筆期貨出金進你選的現金帳戶。"
                        OptionIncomeTransferKind.DONATE ->
                            "從收租可花的錢撥到捐款帳戶時記這一筆，會從可花欠額扣掉，照日期的年份算進那一年的已撥捐款。之後真的捐出去時不用再記。"
                    }
                )
                HedgeNumberField(value = amountText, onValueChange = { amountText = it; error = null }, label = "金額（元）")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = withFutures, onCheckedChange = { withFutures = it; error = null })
                    Text("同時記期貨出金")
                }
                HedgeHint(
                    if (withFutures) {
                        "期貨出入金會多一筆同日期、同金額的一般出金，維持率直接跟著扣，不會記進任何現金帳戶；錢自己從期貨提領，" +
                            "在記帳軟體裡轉帳。刪掉這筆時那筆出金一起刪；在期貨出入金頁改那筆的日期或金額，這筆也跟著改。"
                    } else {
                        "只記在這頁，不會動期貨和現金帳戶；錢要自己轉。"
                    }
                )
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
            TextButton(onClick = { onConfirm(date, kind, amountText, note, withFutures) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
