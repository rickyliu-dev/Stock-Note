package com.example.stock.feature.hedge.settings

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
import com.example.stock.core.domain.hedge.model.HedgeRatioPreset
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.feature.hedge.common.HedgeHint

/**
 * 預設組的名稱輸入（新增、改名共用；空單比例 2026-12-17、出金門檻 2026-12-18 共用）。
 *
 * @param onConfirm 送出名稱；驗證失敗時呼叫端把原因放進 [error]
 */
@Composable
internal fun RatioPresetNameDialog(
    title: String,
    initialName: String,
    message: String?,
    error: String?,
    confirmText: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    InputDialog(
        onDismiss = onDismiss,
        input = name,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                message?.let { HedgeHint(it) }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("名稱（最多 ${HedgeRatioPreset.NAME_MAX_LENGTH} 個字）") },
                    placeholder = { Text("例如：跌多") },
                    singleLine = true,
                    isError = error != null,
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }) { Text(confirmText) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
