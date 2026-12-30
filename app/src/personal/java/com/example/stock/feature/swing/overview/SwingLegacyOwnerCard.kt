package com.example.stock.feature.swing.overview

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Button
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.stock.core.domain.swing.model.SwingLegacyRecords
import com.example.stock.core.domain.swing.model.SwingRecordOwner
import com.example.stock.feature.swing.common.SwingHint
import com.example.stock.feature.swing.common.SwingSectionCard

/**
 * 更新前的結算紀錄沒有存是哪個帳戶的，App 找不到證據時請使用者選（2026-12-30）。
 * 目前的波段帳戶有可能是原本的帳戶時先選好；那時候還沒有交易的新帳戶不列。
 */
@Composable
fun SwingLegacyOwnerCard(legacy: SwingLegacyRecords, onConfirm: (Long) -> Unit) {
    var selectedId by rememberSaveable { mutableStateOf(legacy.suggestedAccountId) }

    SwingSectionCard(title = "這些結算是哪個帳戶的？") {
        SwingHint(
            "季結算改成每個帳戶分開算。以前的紀錄（${legacy.quarters.joinToString("、")}）沒有存帳戶，" +
                "請選原本的波段帳戶，選完才能繼續結算。只會標上帳戶，數字都不變。"
        )
        legacy.candidates.forEach { account ->
            OwnerRow(account.name, selected = selectedId == account.id) { selectedId = account.id }
        }
        OwnerRow("原本的帳戶已經刪掉了，留著看就好", selected = selectedId == SwingRecordOwner.DELETED) {
            selectedId = SwingRecordOwner.DELETED
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(onClick = { selectedId?.let(onConfirm) }, enabled = selectedId != null) { Text("確認") }
        }
    }
}

@Composable
private fun OwnerRow(text: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect)
        Text(text)
    }
}
