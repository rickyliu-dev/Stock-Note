package com.example.stock.feature.hedge.margin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import com.example.stock.core.ui.component.LocalDateSaver
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField
import kotlinx.datetime.LocalDate

/**
 * 輸入本週維持率（權益總值、原始保證金合計），週檢視頁用。雜項 25：存好後只保留這一筆。
 *
 * @param defaultOriginalMarginTotal 預設帶入的原始保證金合計（Σ 口數 × 每口原始保證金），可改；null 代表不帶入
 * @param showMarginSetupHint 有部位但每口原始保證金還是 0：提示先去契約設定
 * @param defaultEquity 預設帶入的權益總值（卡 56：記錄出入金後「同時更新維持率紀錄？」）；null 代表空白
 * @param title 對話框標題；@param dismissText 取消鈕的文字（卡 56 用「略過」）
 */
@Composable
fun MarginRecordDialog(
    today: LocalDate,
    defaultOriginalMarginTotal: Long?,
    showMarginSetupHint: Boolean,
    onDismiss: () -> Unit,
    defaultEquity: Long? = null,
    title: String = "輸入維持率",
    dismissText: String = "取消",
    message: String? = null,
    onConfirm: (
        date: LocalDate,
        equityText: String,
        originalMarginText: String,
        note: String,
        onResult: (String?) -> Unit
    ) -> Unit
) {
    var date by rememberSaveable(stateSaver = LocalDateSaver) { mutableStateOf(today) }
    var equityText by rememberSaveable { mutableStateOf(defaultEquity?.toString().orEmpty()) }
    var marginText by rememberSaveable { mutableStateOf(defaultOriginalMarginTotal?.toString().orEmpty()) }
    var note by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    InputDialog(
        onDismiss = onDismiss,
        input = listOf(date, equityText, marginText, note),
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                message?.let { HedgeHint(it) }
                HedgeDateField(label = "日期", date = date, onDateChange = { date = it })
                HedgeNumberField(
                    value = equityText,
                    onValueChange = { equityText = it; error = null },
                    label = "權益總值（元）",
                    supportingText = "期貨商 App 上的權益總值（權益數＋未沖銷選擇權市值），不是權益數"
                )
                HedgeNumberField(
                    value = marginText,
                    onValueChange = { marginText = it; error = null },
                    label = "原始保證金合計（元）",
                    supportingText = if (defaultOriginalMarginTotal != null) {
                        "已帶入：口數 × 每口原始保證金，可以改"
                    } else {
                        null
                    }
                )
                if (showMarginSetupHint) {
                    HedgeHint("契約設定的每口原始保證金還是 0，所以沒有帶入預設值。可以先到「契約設定」輸入。")
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("備註") },
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(date, equityText, marginText, note) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(dismissText) }
        }
    )
}
