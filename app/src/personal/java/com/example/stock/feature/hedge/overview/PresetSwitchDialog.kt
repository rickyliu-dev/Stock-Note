package com.example.stock.feature.hedge.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.example.stock.core.domain.hedge.decision.HedgeDecisionKind
import com.example.stock.core.domain.hedge.decision.HedgeDecisionLog
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.feature.hedge.common.HedgeHint
import kotlinx.serialization.Serializable

/** 等著確認的切換：哪一種、切到哪一組 */
@Serializable
internal data class PendingPresetSwitch(
    val kind: HedgeDecisionKind,
    val presetId: Long,
    val presetName: String,
    /** 切換後的數字，例如「25%–35%（目標 30%）」 */
    val summary: String
)

/**
 * 切換預設組前的確認（2026-12-19，避險決策紀錄）：可以順手記一句為什麼切換，不填也能切。
 * 切換後在避險設定 →「決策紀錄」看得到，原因之後也能補或改。
 */
@Composable
internal fun PresetSwitchDialog(
    pending: PendingPresetSwitch,
    onConfirm: (reason: String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by rememberSaveable { mutableStateOf("") }
    InputDialog(
        onDismiss = onDismiss,
        input = reason,
        title = { Text("切換到「${pending.presetName}」") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HedgeHint("${pending.kind.label}改成 ${pending.summary}。")
                ReasonField(value = reason, onValueChange = { reason = it })
                HedgeHint("會記進「決策紀錄」，之後回頭看當時怎麼判斷的。")
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(reason) }) { Text("切換") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/** 原因輸入欄（切換確認和紀錄頁補原因共用）：一行、選填 */
@Composable
internal fun ReasonField(value: String, onValueChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(it.take(HedgeDecisionLog.REASON_MAX_LENGTH)) },
        label = { Text("原因（選填）") },
        placeholder = { Text("例如：大盤跌破季線，先多留現金") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}
