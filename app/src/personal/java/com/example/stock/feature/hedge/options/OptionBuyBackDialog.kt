package com.example.stock.feature.hedge.options

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import com.example.stock.core.ui.component.LocalDateSaver
import com.example.stock.core.ui.component.SelectChip
import androidx.compose.material3.MaterialTheme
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
import com.example.stock.core.domain.hedge.model.HedgeCashAccountRow
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeNumberField
import kotlinx.datetime.LocalDate

/**
 * 記錄一筆收租買回（卡 57）。
 *
 * 2026-12-17（Ricky）：不再一起記現貨買進。存檔時記一筆同日期、同金額的一般期貨出金，全額進選的現金帳戶，
 * 買回欠額照這個金額扣；股票他自己到交易紀錄照平常記。
 *
 * 2026-12-22（Ricky）：加「同時記期貨出金」勾選，預設勾（和記錄可花一樣）。不勾時只扣買回欠額，
 * 不記期貨出金也不進現金帳戶，帳戶選擇藏起來。
 *
 * @param owed 目前的買回欠額（> 0 才顯示並帶入金額）
 * @param cashAccounts 出金可以進的現金帳戶（勾選參與避險的）
 * @param defaultAccountId 預設帶入的現金帳戶，讀到之前是 null；不在清單裡就不預選
 */
@Composable
fun OptionBuyBackDialog(
    today: LocalDate,
    owed: Long?,
    cashAccounts: List<HedgeCashAccountRow>,
    defaultAccountId: Long?,
    onDismiss: () -> Unit,
    onConfirm: (
        date: LocalDate,
        amountText: String,
        cashAccountId: Long?,
        note: String,
        withFuturesWithdrawal: Boolean,
        onResult: (String?) -> Unit
    ) -> Unit
) {
    var date by rememberSaveable(stateSaver = LocalDateSaver) { mutableStateOf(today) }
    var amountText by rememberSaveable { mutableStateOf(owed?.takeIf { it > 0L }?.toString().orEmpty()) }
    var note by rememberSaveable { mutableStateOf("") }
    var pickedAccountId by rememberSaveable { mutableStateOf<Long?>(null) }
    val accountId = pickedAccountId
        ?: defaultAccountId?.takeIf { id -> cashAccounts.any { it.accountId == id } }
    var withFutures by rememberSaveable { mutableStateOf(true) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    InputDialog(
        onDismiss = onDismiss,
        input = listOf(date, amountText, pickedAccountId, withFutures, note),
        title = { Text("記錄買回") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HedgeHint("買回欠額照這個金額扣。買股票請自己到交易紀錄照平常記。")
                owed?.takeIf { it > 0L }?.let { HedgeLabelValue("目前買回欠額", HedgeFormat.money(it)) }
                HedgeDateField(label = "日期", date = date, onDateChange = { date = it })
                HedgeNumberField(value = amountText, onValueChange = { amountText = it; error = null }, label = "金額（元）")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = withFutures, onCheckedChange = { withFutures = it; error = null })
                    Text("同時記期貨出金")
                }
                if (withFutures) {
                    HedgeHint("會記一筆同日期、同金額的一般期貨出金（不是空單取利出金），錢進下面選的現金帳戶，維持率直接跟著扣。")
                    Text("出金進哪個現金帳戶", style = MaterialTheme.typography.labelLarge)
                    if (cashAccounts.isEmpty()) {
                        HedgeHint("還沒有勾選參與避險的現金帳戶，請先到「現金帳戶」勾選。", isError = true)
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        cashAccounts.forEach { account ->
                            SelectChip(
                                selected = accountId == account.accountId,
                                onClick = { pickedAccountId = account.accountId; error = null },
                                label = { Text(account.name) }
                            )
                        }
                    }
                    HedgeHint("刪掉這筆時，那筆出金和現金帳戶那筆入金一起刪；在期貨出入金頁改那筆的日期或金額，這筆也跟著改。")
                } else {
                    HedgeHint("只記在這頁、扣買回欠額，不會動期貨和現金帳戶；錢要自己轉。")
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
            TextButton(onClick = { onConfirm(date, amountText, accountId, note, withFutures) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
