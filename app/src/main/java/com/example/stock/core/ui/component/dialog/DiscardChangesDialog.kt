package com.example.stock.core.ui.component.dialog

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable

/**
 * 設定頁離開時自動儲存失敗（有欄位不合法）時問「放棄修改？」（雜項 15）。
 *
 * @param reason 哪裡不合法，例如「區間下限要是數字」
 * @param onDiscard 放棄修改：不儲存，直接離開
 * @param onStay 留下：回去修改
 */
@Composable
fun DiscardChangesDialog(
    reason: String,
    onDiscard: () -> Unit,
    onStay: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onStay,
        title = { Text("放棄修改？") },
        text = { Text("$reason。\n放棄修改會直接離開，這次的修改都不會儲存。") },
        confirmButton = {
            TextButton(onClick = onDiscard) {
                Text("放棄修改", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onStay) { Text("留下修改") }
        }
    )
}
