package com.example.stock.feature.move

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import com.example.stock.core.domain.stockmove.StockMovePreview

/**
 * 換帳戶前的確認視窗，首頁多選和明細頁多選共用（2026-12-30）。
 * 先把會補哪些現金紀錄、季結算會怎麼算說清楚，算好以前不能按確定。
 */
@Composable
fun StockMoveConfirmDialog(
    title: String,
    question: String,
    loadPreview: suspend () -> StockMovePreview?,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var preview by remember { mutableStateOf<StockMovePreview?>(null) }
    LaunchedEffect(Unit) { preview = loadPreview() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(question)
                Text(StockMoveTexts.RULE)
                preview?.let { loaded ->
                    StockMoveTexts.cashLines(loaded.plan).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                    loaded.notices.forEach { notice ->
                        Text(
                            text = notice.text,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (notice.isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onConfirm, enabled = preview != null) { Text("確定移動") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}
