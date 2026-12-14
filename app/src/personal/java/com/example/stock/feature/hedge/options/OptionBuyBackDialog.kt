package com.example.stock.feature.hedge.options

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.hedge.calc.OptionBuyBackCalculator
import com.example.stock.core.domain.hedge.model.HedgeSymbolRow
import com.example.stock.core.domain.hedge.calc.Times100Parser
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeNumberField
import kotlinx.datetime.LocalDate

/**
 * 記錄一筆收租買回現貨（卡 57，2026-12-14）：選帳戶與標的、填成交價和股數，
 * 存檔時同時寫成核心那個帳戶的現貨買進，不用到交易紀錄再記一次。
 * 手續費空白時照核心「台股設定」自動估，可以改。
 *
 * @param owed 目前的買回欠額（> 0 才顯示，當參考）
 * @param estimateFee 估手續費；成交價或股數還沒填好時回傳 null
 */
@Composable
fun OptionBuyBackDialog(
    today: LocalDate,
    candidates: List<HedgeSymbolRow>,
    accountNames: Map<Long, String>,
    owed: Long?,
    estimateFee: suspend (symbol: String, priceText: String, sharesText: String) -> Long?,
    onDismiss: () -> Unit,
    onConfirm: (
        date: LocalDate,
        candidate: HedgeSymbolRow?,
        priceText: String,
        sharesText: String,
        feeText: String,
        note: String,
        onResult: (String?) -> Unit
    ) -> Unit
) {
    var date by remember { mutableStateOf(today) }
    var candidate by remember { mutableStateOf(candidates.singleOrNull()) }
    var picking by remember { mutableStateOf(false) }
    var priceText by remember { mutableStateOf("") }
    var sharesText by remember { mutableStateOf("") }
    var feeText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var estimatedFee by remember { mutableStateOf<Long?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(candidate, priceText, sharesText) {
        estimatedFee = candidate?.let { estimateFee(it.symbol, priceText, sharesText) }
    }

    val price = Times100Parser.parse(priceText)
    val shares = sharesText.trim().replace(",", "").toLongOrNull()
    val fee = feeText.trim().replace(",", "").toLongOrNull() ?: estimatedFee
    val total = if (price != null && price > 0L && shares != null && shares > 0L && fee != null) {
        OptionBuyBackCalculator.total(price, shares, fee)
    } else {
        null
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("記錄買回現貨") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HedgeHint("存檔時會一起記成這個帳戶的現貨買進，不用到交易紀錄再記一次。")
                owed?.takeIf { it > 0L }?.let { HedgeLabelValue("目前買回欠額", HedgeFormat.money(it)) }
                HedgeDateField(label = "成交日", date = date, onDateChange = { date = it })
                OutlinedButton(onClick = { picking = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        candidate?.let { "${accountNames[it.accountId].orEmpty()}　${it.symbol} ${it.name}" }
                            ?: "選擇帳戶和標的"
                    )
                }
                HedgeNumberField(
                    value = priceText,
                    onValueChange = { priceText = it; error = null },
                    label = "成交價",
                    decimal = true
                )
                HedgeNumberField(value = sharesText, onValueChange = { sharesText = it; error = null }, label = "股數")
                HedgeNumberField(
                    value = feeText,
                    onValueChange = { feeText = it; error = null },
                    label = "手續費（元）",
                    supportingText = estimatedFee?.let { "空白 = 照台股設定估 ${HedgeFormat.money(it)}" }
                        ?: "空白 = 照台股設定自動估"
                )
                total?.let { HedgeLabelValue("買進總額（記進買回）", HedgeFormat.money(it), emphasized = true) }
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
            TextButton(
                onClick = { onConfirm(date, candidate, priceText, sharesText, feeText, note) { error = it } }
            ) { Text("儲存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )

    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text("選擇買回的標的") },
            text = {
                if (candidates.isEmpty()) {
                    HedgeHint("新台幣帳戶裡沒有持股或勾選計入避險的標的可以選。")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 400.dp)) {
                        items(candidates, key = { "${it.accountId}-${it.symbol}" }) { row ->
                            ListItem(
                                headlineContent = { Text("${row.symbol} ${row.name}") },
                                overlineContent = { Text(accountNames[row.accountId].orEmpty()) },
                                modifier = Modifier.clickable {
                                    candidate = row
                                    error = null
                                    picking = false
                                }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { picking = false }) { Text("取消") }
            }
        )
    }
}
