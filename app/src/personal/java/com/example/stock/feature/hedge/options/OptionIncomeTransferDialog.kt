package com.example.stock.feature.hedge.options

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.hedge.model.HedgeCashAccountRow
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField
import kotlinx.datetime.LocalDate

/**
 * 記錄一筆收租錢的可花或撥捐款（卡 57）。
 * 買回現貨改用 [OptionBuyBackDialog]，會一起記成核心的現貨買進。
 *
 * 2026-12-16：「同時記期貨出金」預設勾，存檔時多記一筆同日期、同金額的一般期貨出金（不是空單取利出金），
 * 全額進選的現金帳戶；兩筆連動，刪一筆另一筆一起刪。
 *
 * @param initialAmount 預設帶入的欠額或今年還差的捐款（> 0 才帶）
 * @param cashAccounts 期貨出金可以進的現金帳戶（勾選參與避險的）
 * @param defaultAccountId 預設帶入的現金帳戶；和期貨出入金頁同一個規則，讀到之前是 null
 */
@Composable
fun OptionIncomeTransferDialog(
    today: LocalDate,
    initialKind: OptionIncomeTransferKind,
    initialAmount: Long?,
    cashAccounts: List<HedgeCashAccountRow>,
    defaultAccountId: Long?,
    onDismiss: () -> Unit,
    onConfirm: (
        date: LocalDate,
        kind: OptionIncomeTransferKind,
        amountText: String,
        note: String,
        withFuturesWithdrawal: Boolean,
        cashAccountId: Long?,
        onResult: (String?) -> Unit
    ) -> Unit
) {
    var date by remember { mutableStateOf(today) }
    var kind by remember { mutableStateOf(initialKind) }
    var amountText by remember { mutableStateOf(initialAmount?.takeIf { it > 0L }?.toString().orEmpty()) }
    var note by remember { mutableStateOf("") }
    var withFutures by remember { mutableStateOf(true) }
    var pickedAccountId by remember { mutableStateOf<Long?>(null) }
    val accountId = pickedAccountId ?: defaultAccountId
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("記錄可花／撥捐款") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HedgeDateField(label = "日期", date = date, onDateChange = { date = it })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(OptionIncomeTransferKind.SPEND, OptionIncomeTransferKind.DONATE).forEach { option ->
                        FilterChip(
                            selected = kind == option,
                            onClick = { kind = option; error = null },
                            label = { Text(option.label) }
                        )
                    }
                }
                HedgeHint(
                    when (kind) {
                        OptionIncomeTransferKind.SPEND ->
                            "可花不走空單取利的獎勵比例，所以連動的期貨出金是一般出金，不是空單取利出金，全額進現金帳戶。"
                        OptionIncomeTransferKind.BUY_BACK ->
                            "買回現貨請用「記錄買回」，會一起記成現貨買進。"
                        OptionIncomeTransferKind.DONATE ->
                            "從收租可花的錢撥到捐款帳戶時記這一筆，會從可花欠額扣掉，照日期的年份算進那一年的已撥捐款。之後真的捐出去時不用再記。"
                    }
                )
                HedgeNumberField(value = amountText, onValueChange = { amountText = it; error = null }, label = "金額（元）")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = withFutures, onCheckedChange = { withFutures = it; error = null })
                    Text("同時記期貨出金")
                }
                if (withFutures) {
                    HedgeHint(
                        "期貨出入金會多一筆同日期、同金額的一般出金，現金帳戶多一筆入金。" +
                            "刪掉這筆時那筆出金一起刪；在期貨出入金頁改那筆的日期或金額，這筆也跟著改。"
                    )
                    Text("出金進哪個現金帳戶", style = MaterialTheme.typography.labelLarge)
                    if (cashAccounts.isEmpty()) {
                        HedgeHint("還沒有勾選參與避險的現金帳戶，請先到「現金帳戶」勾選，或取消勾選上面這格。", isError = true)
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        cashAccounts.forEach { account ->
                            FilterChip(
                                selected = accountId == account.accountId,
                                onClick = { pickedAccountId = account.accountId; error = null },
                                label = { Text(account.name) }
                            )
                        }
                    }
                } else {
                    HedgeHint("只記在這頁，不會動期貨和現金帳戶；錢要自己轉。")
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
            TextButton(onClick = { onConfirm(date, kind, amountText, note, withFutures, accountId) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
