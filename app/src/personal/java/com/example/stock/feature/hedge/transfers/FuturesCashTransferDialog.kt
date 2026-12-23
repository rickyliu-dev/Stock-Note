package com.example.stock.feature.hedge.transfers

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
import com.example.stock.core.domain.hedge.calc.ShortProfitRewardCalculator
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.HedgeCashAccountRow
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField
import kotlinx.datetime.LocalDate

/**
 * 新增／修改一筆期貨出入金（卡 56）。存檔時核心現金帳戶那筆一起寫入或修改。
 *
 * @param accounts 可以選的現金帳戶（勾選、開現金管理、新台幣）
 * @param directionEditable 新增時可以選方向；從參考動作進來或修改時固定
 * @param onDelete 修改時才有：刪除這筆（呼叫端先跳確認）
 * @param rewardPct 空單取利出金分給獎勵帳戶的百分比 X（規則參數，說明書 v0.11）；修改舊紀錄時是記錄當時的 X
 * @param initialShortProfit 出金時「空單取利」預設勾不勾：新增出金預設勾，修改時照原本那筆
 * @param hasCashLeg 修改只記期貨出金、沒有現金帳戶的那種時是 false：不顯示空單取利和現金帳戶（2026-12-16）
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
    rewardPct: Long,
    initialShortProfit: Boolean,
    hasCashLeg: Boolean = true,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onConfirm: (
        date: LocalDate,
        direction: FuturesCashTransferDirection,
        amountText: String,
        accountId: Long?,
        note: String,
        isShortProfit: Boolean,
        onResult: (String?) -> Unit
    ) -> Unit
) {
    var date by rememberSaveable(stateSaver = LocalDateSaver) { mutableStateOf(initialDate) }
    var direction by rememberSaveable { mutableStateOf(initialDirection) }
    var amountText by rememberSaveable { mutableStateOf(initialAmount?.toString().orEmpty()) }
    var accountId by rememberSaveable { mutableStateOf(initialAccountId) }
    var note by rememberSaveable { mutableStateOf(initialNote) }
    var isShortProfit by rememberSaveable { mutableStateOf(initialShortProfit) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    InputDialog(
        onDismiss = onDismiss,
        input = listOf(date, direction, amountText, accountId, note, isShortProfit),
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
                            SelectChip(
                                selected = direction == option,
                                onClick = { direction = option; error = null },
                                label = { Text(option.label) }
                            )
                        }
                    }
                } else {
                    Text(direction.label, style = MaterialTheme.typography.titleSmall)
                }
                val splitting = hasCashLeg && direction == FuturesCashTransferDirection.WITHDRAW && isShortProfit
                HedgeHint(
                    when {
                        !hasCashLeg -> "只記期貨出金，沒有記進現金帳戶。可以改日期、金額和備註。"
                        splitting -> "期貨帳戶出金，$rewardPct% 進獎勵帳戶，其餘在現金帳戶多一筆「入金」。"
                        else -> directionHint(direction)
                    }
                )
                HedgeNumberField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = "金額（元）"
                )
                if (hasCashLeg && direction == FuturesCashTransferDirection.WITHDRAW) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isShortProfit, onCheckedChange = { isShortProfit = it; error = null })
                        Text("空單取利出金（$rewardPct% 進獎勵帳戶）")
                    }
                    if (splitting) ShortProfitSplitPreview(amountText, rewardPct)
                }
                if (hasCashLeg) {
                    Text("現金帳戶", style = MaterialTheme.typography.labelLarge)
                    if (accounts.isEmpty()) {
                        HedgeHint("還沒有勾選參與避險的現金帳戶，請先到「現金帳戶」勾選。", isError = true)
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        accounts.forEach { account ->
                            SelectChip(
                                selected = accountId == account.accountId,
                                onClick = { accountId = account.accountId; error = null },
                                label = { Text(account.name) }
                            )
                        }
                        // 修改舊紀錄時，原帳戶可能已取消勾選或已刪除：照樣顯示，保持原值
                        val current = accountId
                        if (current != null && accounts.none { it.accountId == current }) {
                            SelectChip(selected = true, onClick = {}, label = { Text("原帳戶（已取消勾選或已刪除）") })
                        }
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
            TextButton(onClick = { onConfirm(date, direction, amountText, accountId, note, isShortProfit) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            Row {
                onDelete?.let { TextButton(onClick = it) { Text("刪除") } }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

/** 存檔前顯示拆分金額（說明書 v0.11）：用和存檔同一個計算，金額還沒填好時不顯示數字 */
@Composable
private fun ShortProfitSplitPreview(amountText: String, rewardPct: Long) {
    val amount = amountText.replace(",", "").trim().toLongOrNull()?.takeIf { it > 0L }
    if (amount == null) {
        HedgeHint("輸入金額後會顯示拆分。")
        return
    }
    val split = ShortProfitRewardCalculator.split(amount, rewardPct)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("獎勵帳戶 ${HedgeFormat.money(split.reward)}（只能花，不進待分配）", style = MaterialTheme.typography.bodyMedium)
        Text("回現金帳戶 ${HedgeFormat.money(split.toCash)}", style = MaterialTheme.typography.bodyMedium)
        if (split.toCash == 0L) HedgeHint("全部進獎勵帳戶，現金帳戶不會多一筆入金。")
    }
}

private fun directionHint(direction: FuturesCashTransferDirection): String = when (direction) {
    FuturesCashTransferDirection.WITHDRAW -> "期貨帳戶出金，現金帳戶會多一筆「入金」。"
    FuturesCashTransferDirection.DEPOSIT -> "從現金帳戶轉入期貨，現金帳戶會多一筆「出金」。"
}
