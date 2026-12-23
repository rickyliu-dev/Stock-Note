package com.example.stock.feature.hedge.debt

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.debt.PledgeAlertThresholds
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField

/**
 * 質押維持率的兩條提醒線（2026-12-18）：低於「注意」黃字、低於「要先補錢」紅字。
 * 從資產頁「負債」分頁右上角的齒輪打開。
 */
@Composable
fun PledgeAlertDialog(
    initial: PledgeAlertThresholds,
    onDismiss: () -> Unit,
    onConfirm: (watchText: String, topUpText: String, onResult: (String?) -> Unit) -> Unit
) {
    var watchText by rememberSaveable { mutableStateOf(initial.watchPercent.toString()) }
    var topUpText by rememberSaveable { mutableStateOf(initial.topUpPercent.toString()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    InputDialog(
        onDismiss = onDismiss,
        input = listOf(watchText, topUpText),
        title = { Text("質押維持率提醒") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HedgeNumberField(
                    value = watchText,
                    onValueChange = {
                        watchText = it
                        error = null
                    },
                    label = "低於多少 % 黃字「注意」",
                    supportingText = "預設 ${PledgeAlertThresholds.DEFAULT_WATCH_PERCENT}"
                )
                HedgeNumberField(
                    value = topUpText,
                    onValueChange = {
                        topUpText = it
                        error = null
                    },
                    label = "低於多少 % 紅字「要先補錢」",
                    supportingText = "預設 ${PledgeAlertThresholds.DEFAULT_TOP_UP_PERCENT}，要比上面低"
                )
                HedgeHint("一般券商 130% 追繳，實際以你的券商為準；提醒線設高一點，才有時間補錢。")
                HedgeHint("要跌破時推通知：避險設定 → 維持率通知，打開「質押維持率」。")
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(watchText, topUpText) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = {
                        watchText = PledgeAlertThresholds.DEFAULT_WATCH_PERCENT.toString()
                        topUpText = PledgeAlertThresholds.DEFAULT_TOP_UP_PERCENT.toString()
                        error = null
                    }
                ) { Text("恢復預設") }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}
