package com.example.stock.feature.hedge.overview

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.stock.core.ui.component.SelectChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.hedge.model.CheckpointStatus
import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.RebalanceReason
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeNumberField
import com.example.stock.feature.hedge.history.label

/**
 * 記錄再平衡的對話框。App 不替使用者決定口數：流程是「先到期貨部位頁把部位改好，再回來記錄」，
 * 所以調整後口數直接用目前的口數，調整前口數由使用者填。
 */
@Composable
fun RebalanceDialog(
    overview: HedgeOverview,
    onDismiss: () -> Unit,
    onConfirm: (reason: RebalanceReason, lotsBeforeText: String, note: String, onResult: (String?) -> Unit) -> Unit
) {
    // 原因的預設值：還沒有基準 → 建立基準；已到檢查點 → 那個檢查點的原因；其餘 → 市值變動
    val defaultReason = when (val status = overview.checkpoint.status) {
        CheckpointStatus.NoBaseline -> RebalanceReason.INITIAL
        is CheckpointStatus.Reached -> status.reason
        CheckpointStatus.NotReached -> RebalanceReason.VALUE_MOVE
    }
    var reason by rememberSaveable { mutableStateOf(defaultReason) }
    var lotsBeforeText by rememberSaveable { mutableStateOf(overview.netShortLots.toString()) }
    var note by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    InputDialog(
        onDismiss = onDismiss,
        input = listOf(reason, lotsBeforeText, note),
        title = { Text("記錄再平衡") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HedgeHint("請先到「期貨部位」把部位改好，再回來記錄。這裡會把現在的數字存起來，之後的市值變動從這個基礎重新起算。檢查後決定不動也可以記錄。")
                // 卡 55 已確認 2：紀錄當天的交易算進這一次的實際市值
                HedgeHint("先把今天的買賣記帳，再記錄再平衡。今天的交易會算在這一次，不算進下一期。")
                HedgeLabelValue("避險基礎", HedgeFormat.money(overview.baseValue))
                HedgeLabelValue("淨空單名目", HedgeFormat.money(overview.notional.net))
                HedgeLabelValue("比例", overview.ratio.ratio?.let { HedgeFormat.percent(it) } ?: "—")
                HedgeLabelValue("調整後口數（目前）", HedgeLotsText.netShortLots(overview))
                if (overview.unmatchedLongs.isNotEmpty()) {
                    // 雜項 20：口數只記同契約的淨空單，別的契約的多單不算進口數
                    HedgeHint("口數只算同一個契約；另有 ${overview.unmatchedLongs.joinToString("、") { "${it.contractCode} 多單 ${it.lots} 口" }}，不算進口數。")
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RebalanceReason.entries.forEach { option ->
                        SelectChip(
                            selected = reason == option,
                            onClick = { reason = option },
                            label = { Text(option.label()) }
                        )
                    }
                }
                HedgeNumberField(
                    value = lotsBeforeText,
                    onValueChange = { lotsBeforeText = it; error = null },
                    label = "調整前口數",
                    supportingText = "和目前口數相同代表檢查後不動"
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
            TextButton(onClick = { onConfirm(reason, lotsBeforeText, note) { error = it } }) { Text("記錄") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
