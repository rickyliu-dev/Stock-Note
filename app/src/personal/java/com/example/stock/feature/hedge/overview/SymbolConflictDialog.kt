package com.example.stock.feature.hedge.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.hedge.HedgeSymbolConfig
import com.example.stock.core.domain.hedge.model.SuffixedSymbolConflict
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint

/**
 * 詢問同一檔股票的多筆舊避險設定要保留哪一筆（雜項 19）。不預先選，避免沒看就按保留。
 * 「稍後再說」只在這次開啟週檢視頁時不再問；下次進來還會問。
 */
@Composable
fun SymbolConflictDialog(
    conflict: SuffixedSymbolConflict,
    onLater: () -> Unit,
    onKeep: (HedgeSymbolConfig) -> Unit
) {
    var selected by remember(conflict) { mutableStateOf<HedgeSymbolConfig?>(null) }

    AlertDialog(
        onDismissRequest = onLater,
        title = { Text("${conflict.code} 有 ${conflict.options.size} 筆舊設定") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HedgeHint(
                    "「${conflict.accountName}」的 ${conflict.code} 以前用不同代號寫法各存了一筆避險設定，現在要合併成一筆。" +
                        "請選要保留哪一筆的勾選與權重；選好之前這檔不計入避險基礎。"
                )
                Column(Modifier.selectableGroup()) {
                    conflict.options.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = selected == option,
                                    onClick = { selected = option },
                                    role = Role.RadioButton
                                )
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = selected == option, onClick = null)
                            Text(
                                text = "${option.symbol}　${if (option.includeInExposure) "計入避險" else "不計入"}、" +
                                    "權重 ${HedgeFormat.weight(option.weightTimes100)}",
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { selected?.let(onKeep) }, enabled = selected != null) { Text("保留") }
        },
        dismissButton = {
            TextButton(onClick = onLater) { Text("稍後再說") }
        }
    )
}
