package com.example.stock.feature.hedge.options

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField

/** 選擇權收租的參數（卡 57）：每點金額、履約價距離幅度、虧損佔比上限、取利倍數、可花比例 */
@Composable
fun OptionRentConfigDialog(
    config: OptionRentConfig,
    onDismiss: () -> Unit,
    onReset: () -> Unit,
    onConfirm: (
        pointValueText: String,
        distanceText: String,
        lossShareText: String,
        multipleText: String,
        spendText: String,
        onResult: (String?) -> Unit
    ) -> Unit
) {
    var pointValueText by remember { mutableStateOf(config.pointValue.toString()) }
    var distanceText by remember { mutableStateOf(HedgeFormat.bpNumber(config.strikeDistanceBp)) }
    var lossShareText by remember { mutableStateOf(HedgeFormat.bpNumber(config.lossShareBp)) }
    var multipleText by remember { mutableStateOf(HedgeFormat.priceInput(config.takeProfitMultipleTimes100)) }
    var spendText by remember { mutableStateOf(HedgeFormat.bpNumber(config.spendBp)) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("收租參數") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HedgeNumberField(
                    value = pointValueText,
                    onValueChange = { pointValueText = it; error = null },
                    label = "每點金額（元）",
                    supportingText = "台指選擇權 50"
                )
                HedgeNumberField(
                    value = distanceText,
                    onValueChange = { distanceText = it; error = null },
                    label = "履約價距離幅度（%）",
                    decimal = true
                )
                HedgeNumberField(
                    value = lossShareText,
                    onValueChange = { lossShareText = it; error = null },
                    label = "虧損佔比上限（%）",
                    decimal = true,
                    supportingText = "預設 33.33%（1/3）"
                )
                HedgeHint("風險預算 = 名目（Call 長方、Put 淨空單）× 履約價距離幅度 × 虧損佔比上限。")
                HedgeNumberField(
                    value = multipleText,
                    onValueChange = { multipleText = it; error = null },
                    label = "取利倍數",
                    decimal = true,
                    supportingText = "建議取利 = 這組最大虧損 × 倍數，預設 2"
                )
                HedgeNumberField(
                    value = spendText,
                    onValueChange = { spendText = it; error = null },
                    label = "可花比例（%）",
                    decimal = true,
                    supportingText = "可用資金裡可花的比例，其餘買回現貨；預設 50%"
                )
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(pointValueText, distanceText, lossShareText, multipleText, spendText) { error = it }
            }) { Text("儲存") }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onReset) { Text("恢復預設") }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}
