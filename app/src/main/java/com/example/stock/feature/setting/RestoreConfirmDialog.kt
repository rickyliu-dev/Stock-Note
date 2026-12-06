package com.example.stock.feature.setting

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * 還原前的確認框（本地與雲端共用，雜項 22）。
 *
 * @param details 備份資訊，一行一項，例如「備份時間：2026-12-06 15:34」
 */
@Composable
fun RestoreConfirmDialog(
    details: List<String>,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("確認還原") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                details.forEach { Text(it) }
                Text(
                    text = "會覆蓋目前手機上的所有資料，並自動重啟 App。",
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("還原", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}
