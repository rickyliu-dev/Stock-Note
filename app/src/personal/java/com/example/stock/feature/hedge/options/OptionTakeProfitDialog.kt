package com.example.stock.feature.hedge.options

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.hedge.calc.OptionTakeProfitCalculator
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import com.example.stock.core.ui.component.LocalDateSaver
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeNumberField
import kotlinx.datetime.LocalDate

/**
 * 記錄這組價差的取利（卡 57）：突破點位後從 00685L 賣現貨取利。
 * 建議金額 = 這組最大虧損 × 取利倍數，可以改成實收金額。已經取利過的組要提醒（未來人不建議重複取利）。
 */
@Composable
fun OptionTakeProfitDialog(
    row: OptionSpreadRow,
    config: OptionRentConfig,
    today: LocalDate,
    onDismiss: () -> Unit,
    onClear: (onResult: (String?) -> Unit) -> Unit,
    onConfirm: (date: LocalDate, amountText: String, onResult: (String?) -> Unit) -> Unit
) {
    val spread = row.spread
    val maxLoss = row.figures.maxLoss
    val suggested = OptionTakeProfitCalculator.suggested(maxLoss, config.takeProfitMultipleTimes100)
    var date by rememberSaveable(stateSaver = LocalDateSaver) { mutableStateOf(spread.takeProfitDate ?: today) }
    var amountText by rememberSaveable { mutableStateOf((spread.takeProfitAmount ?: suggested).toString()) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    val amount = amountText.replace(",", "").trim().toLongOrNull()
    val reserve = amount?.let { OptionTakeProfitCalculator.reserve(it, maxLoss) }

    InputDialog(
        onDismiss = onDismiss,
        input = listOf(date, amountText),
        title = { Text("記錄取利") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("${spread.type.label}　${spread.sellStrike}／${spread.buyStrike} × ${spread.sets} 組")
                if (spread.hasTakenProfit) {
                    HedgeHint(
                        "這組已經取利過（${spread.takeProfitDate}，${HedgeFormat.money(spread.takeProfitAmount ?: 0L)}）。" +
                            "未來人不建議同一組重複取利；這裡存檔會改掉原本那筆。",
                        isError = true
                    )
                }
                HedgeLabelValue("這組最大虧損", HedgeFormat.money(maxLoss))
                HedgeLabelValue(
                    "建議取利（× ${HedgeFormat.priceInput(config.takeProfitMultipleTimes100)}）",
                    HedgeFormat.money(suggested),
                    emphasized = true
                )
                HedgeDateField(label = "取利日", date = date, onDateChange = { date = it; error = null })
                HedgeNumberField(
                    value = amountText,
                    onValueChange = { amountText = it; error = null },
                    label = "取利實收（元）",
                    supportingText = "從 00685L 賣現貨實際拿到的錢"
                )
                if (amount != null && reserve != null) {
                    HedgeLabelValue("預留金", HedgeFormat.money(reserve))
                    HedgeLabelValue("取利可用", HedgeFormat.money(amount - reserve))
                    HedgeHint(spendRatioText(spread, config))
                    if (amount < maxLoss) {
                        HedgeHint("取利比這組最大虧損少，虧滿時預留金不夠付。", isError = true)
                    }
                }
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(date, amountText) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            Row {
                if (spread.hasTakenProfit) {
                    TextButton(onClick = { onClear { error = it } }) { Text("清除取利") }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

/** 這筆取利用哪個可花比例：新記的用現在設定，改舊的照記錄當時（和存檔時 OptionRatioStamper 一樣） */
private fun spendRatioText(spread: OptionSpread, config: OptionRentConfig): String {
    val now = HedgeFormat.bp(config.takeProfitSpendBp)
    if (!spread.hasTakenProfit) return "可花比例用現在設定的 $now，記錄後不會跟著設定變。"
    val recorded = spread.takeProfitSpendBpOrLegacy
    return if (recorded == config.takeProfitSpendBp) {
        "可花比例 $now。"
    } else {
        "可花比例照記錄當時的 ${HedgeFormat.bp(recorded)}。要改用現在的 $now，先清除取利再重新記錄。"
    }
}
