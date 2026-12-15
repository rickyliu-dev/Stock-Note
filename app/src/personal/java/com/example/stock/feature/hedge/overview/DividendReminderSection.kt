package com.example.stock.feature.hedge.overview

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import com.example.stock.core.domain.hedge.model.DividendReminder
import com.example.stock.core.domain.hedge.model.DividendReminderKind
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeSectionCard

/**
 * 配息提醒（2026-12-15）：快除息、已除息待記股息，和受影響的股票期貨部位。
 * 沒有提醒時整塊不顯示；抓不到預告表只在有提醒時附一行說明，不打擾。
 */
@Composable
internal fun DividendReminderSection(uiState: DividendReminderUiState, onDismiss: (DividendReminder) -> Unit) {
    if (uiState.reminders.isEmpty()) return
    HedgeSectionCard(title = "配息提醒") {
        uiState.reminders.forEachIndexed { index, reminder ->
            if (index > 0) HorizontalDivider()
            ReminderItem(reminder, onDismiss = { onDismiss(reminder) })
        }
        uiState.error?.let { HedgeHint(it, isError = true) }
        HedgeHint("資料來源：臺灣證券交易所除權除息預告表。")
    }
}

@Composable
private fun ReminderItem(reminder: DividendReminder, onDismiss: () -> Unit) {
    val event = reminder.event
    val date = "${event.exDate.monthNumber}/${event.exDate.dayOfMonth}"
    val title = "${event.code} ${event.name}".trim()
    Column {
        Text(
            text = when (reminder.kind) {
                DividendReminderKind.UPCOMING -> "$title　$date 除息，每股 ${event.cashDividend.toPlainString()} 元"
                DividendReminderKind.RECORD -> "$title　$date 已除息，每股 ${event.cashDividend.toPlainString()} 元"
            },
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold
        )
        if (reminder.shares.signum() > 0) {
            val shares = reminder.shares.toPlainString()
            val cash = HedgeFormat.money(reminder.estimatedCash)
            Text(
                when (reminder.kind) {
                    DividendReminderKind.UPCOMING -> "持有 $shares 股，約可領 $cash 元。除息前一天收盤還持有才領得到。"
                    DividendReminderKind.RECORD -> "持有 $shares 股，約 $cash 元。發放入帳後記得記一筆現金股息。"
                },
                style = MaterialTheme.typography.bodyMedium
            )
        }
        reminder.futures.forEach { impact ->
            val sideText = if (impact.side == FuturesSide.SHORT) "空單" else "多單"
            val amount = HedgeFormat.money(impact.amount)
            Text(
                when (reminder.kind) {
                    DividendReminderKind.UPCOMING -> if (impact.side == FuturesSide.SHORT) {
                        "${impact.contractCode} $sideText ${impact.lots} 口：除息當天權益數會被扣約 $amount 元，扣了之後到期貨部位編輯填上。"
                    } else {
                        "${impact.contractCode} $sideText ${impact.lots} 口：除息當天權益數會加約 $amount 元，到期貨部位編輯填上。"
                    }
                    DividendReminderKind.RECORD ->
                        "${impact.contractCode} $sideText ${impact.lots} 口還沒填除息金額（約 $amount 元），到期貨部位編輯填上。"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
        TextButton(onClick = onDismiss) { Text("不用再提醒") }
    }
}
