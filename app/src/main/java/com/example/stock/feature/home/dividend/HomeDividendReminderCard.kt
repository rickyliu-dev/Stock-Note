package com.example.stock.feature.home.dividend

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.dividend.model.DividendReminderKind
import com.example.stock.core.domain.dividend.model.SpotDividendReminder
import java.text.NumberFormat
import java.util.Locale

/**
 * 首頁的配息提醒卡（2026-12-15）。沒有提醒時整塊不顯示；抓不到預告表只在有提醒時附一行說明，不打擾。
 * 哪幾種要看、要不要整個關掉，在「設定 → 配息提醒」。
 */
@Composable
fun HomeDividendReminderCard(viewModel: HomeDividendReminderViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    if (uiState.reminders.isEmpty()) return
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("配息提醒", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            uiState.reminders.forEachIndexed { index, reminder ->
                if (index > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                ReminderItem(reminder, onDismiss = { viewModel.dismiss(reminder) })
            }
            uiState.error?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Text(
                "資料來源：臺灣證券交易所除權除息預告表。要看哪幾種提醒，可以到設定的「配息提醒」調整。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ReminderItem(reminder: SpotDividendReminder, onDismiss: () -> Unit) {
    val event = reminder.event
    val date = "${event.exDate.monthNumber}/${event.exDate.dayOfMonth}"
    val title = "${event.code} ${event.name}".trim()
    val dividend = event.cashDividend.toPlainString()
    val shares = reminder.shares.toPlainString()
    val cash = NumberFormat.getIntegerInstance(Locale.TAIWAN).format(reminder.estimatedCash)
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Text(
            text = when (reminder.kind) {
                DividendReminderKind.UPCOMING -> "$title　$date 除息，每股 $dividend 元"
                DividendReminderKind.RECORD -> "$title　$date 已除息，每股 $dividend 元"
            },
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            when (reminder.kind) {
                DividendReminderKind.UPCOMING -> "持有 $shares 股，約可領 $cash 元。除息前一天收盤還持有才領得到。"
                DividendReminderKind.RECORD -> "持有 $shares 股，約 $cash 元。發放入帳後記得記一筆現金股息。"
            },
            style = MaterialTheme.typography.bodyMedium
        )
        TextButton(onClick = onDismiss) { Text("不用再提醒") }
    }
}
