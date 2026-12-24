package com.example.stock.feature.hedge.totalasset

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.totalasset.DebtRecalculation
import com.example.stock.core.domain.totalasset.DebtRecalculationDay
import com.example.stock.core.domain.totalasset.TotalAssetSnapshot
import com.example.stock.core.ui.component.LocalDateSaver
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import kotlinx.datetime.LocalDate

/**
 * 重算負債（2026-12-24，過去紀錄）：用現在的負債紀錄算出之前每天該有的負債，列出前後的數字，按「更新」才存。
 *
 * @param recorded App 自動存的紀錄，負債是存下來的原值
 * @param manualDates 有手動紀錄的日子（圖用手動那筆，改了自動那筆也看不出來，所以標示）
 * @param defaultStart 預設從哪天開始：今天以前的第一筆自動紀錄
 */
@Composable
fun DebtRecalculationDialog(
    recorded: List<TotalAssetSnapshot>,
    manualDates: Set<LocalDate>,
    debtRecords: List<DebtRecord>,
    defaultStart: LocalDate,
    today: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (days: List<DebtRecalculationDay>, onSaved: () -> Unit) -> Unit
) {
    var from by rememberSaveable(stateSaver = LocalDateSaver) { mutableStateOf(defaultStart) }
    val days = remember(recorded, debtRecords, from, today) {
        DebtRecalculation.plan(recorded, debtRecords, from, today)
    }
    val startingLater = remember(debtRecords, from, today) {
        DebtRecalculation.startingAfter(debtRecords, from, today)
    }

    InputDialog(
        onDismiss = onDismiss,
        input = from,
        title = { Text("重算負債") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HedgeHint("用現在的負債紀錄，重算 App 自動存的每一天。只改負債，資產和手動紀錄都不動；今天的本來就會自動更新。")
                HedgeHint("質押含那天的未付利息：繳過的利息要先到「負債」校正，日期填繳的那天，不然會多算。還款或再借沒記日期的，用現在的借款金額推。")
                HedgeDateField(label = "從哪天開始", date = from, onDateChange = { from = it })
                if (startingLater.isNotEmpty()) {
                    HedgeHint(
                        "這些負債在借款日（撥款日）以前算 0：" +
                            startingLater.joinToString("、") { "${it.name} ${it.startDate}" } +
                            "。如果其實更早就借了，先到「負債」把日期改對再重算。",
                        isError = true
                    )
                }
                if (days.isEmpty()) {
                    Text("這段期間的負債都和現在的紀錄一樣，沒有要改的。", style = MaterialTheme.typography.bodyMedium)
                } else {
                    Text("會改 ${days.size} 天", style = MaterialTheme.typography.titleSmall)
                    days.forEach { day ->
                        RecalculationRow(day, hasManual = day.date in manualDates)
                        HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(days, onDismiss) }, enabled = days.isNotEmpty()) { Text("更新") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (days.isEmpty()) "關閉" else "取消") }
        }
    )
}

@Composable
private fun RecalculationRow(day: DebtRecalculationDay, hasManual: Boolean) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(day.date.toString(), style = MaterialTheme.typography.bodyLarge)
        Text(
            "負債 ${HedgeFormat.money(day.before)} → ${HedgeFormat.money(day.after)}",
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            "淨值 ${HedgeFormat.money(day.netBefore)} → ${HedgeFormat.money(day.netAfter)}",
            style = MaterialTheme.typography.bodyMedium
        )
        if (hasManual) HedgeHint("這天有手動紀錄，圖還是用手動那筆。")
    }
}
