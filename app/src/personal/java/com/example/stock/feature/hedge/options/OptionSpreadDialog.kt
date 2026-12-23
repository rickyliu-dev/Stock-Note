package com.example.stock.feature.hedge.options

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import com.example.stock.core.ui.component.LocalDateSaver
import com.example.stock.core.ui.component.SelectChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.hedge.calc.OptionExpiryDefaults
import com.example.stock.core.domain.hedge.calc.OptionSpreadCalculator
import com.example.stock.core.domain.hedge.calc.OptionStrikeSuggestionCalculator
import com.example.stock.core.domain.hedge.calc.Times100Parser
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeInputParser
import com.example.stock.feature.hedge.common.HedgeNumberField
import java.math.BigDecimal
import kotlin.math.abs
import kotlinx.datetime.LocalDate

/**
 * 新增／修改／平倉一筆收租價差（卡 57）。
 *
 * @param initial null = 新增
 * @param startClosed 從清單按「平倉」進來時直接勾「已平倉」
 * @param pointValue 每點金額，用來預覽最大虧損／最大獲利
 * @param onDelete 修改時才有：刪除這筆（呼叫端先跳確認）
 * @param index 加權指數；新增時用來建議 SC／SP，按一下帶入賣方履約價（2026-12-15）
 * @param strikeDistanceBp 履約價距離幅度（選擇權設定）
 * @param strikeInterval 履約價間距（點，選擇權設定）
 */
@Composable
fun OptionSpreadDialog(
    initial: OptionSpread?,
    today: LocalDate,
    startClosed: Boolean,
    pointValue: Long,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    index: BigDecimal? = null,
    strikeDistanceBp: Long = OptionRentConfig.DEFAULT.strikeDistanceBp,
    strikeInterval: Long = OptionRentConfig.DEFAULT.strikeIntervalPoints,
    onConfirm: (input: OptionSpreadInput, onResult: (String?) -> Unit) -> Unit
) {
    var openDate by rememberSaveable(stateSaver = LocalDateSaver) { mutableStateOf(initial?.openDate ?: today) }
    var type by rememberSaveable { mutableStateOf(initial?.type ?: OptionSpreadType.CALL) }
    var sellText by rememberSaveable { mutableStateOf(initial?.sellStrike?.toString().orEmpty()) }
    var buyText by rememberSaveable { mutableStateOf(initial?.buyStrike?.toString().orEmpty()) }
    var setsText by rememberSaveable { mutableStateOf(initial?.sets?.toString() ?: "1") }
    var premiumText by rememberSaveable { mutableStateOf(initial?.premiumTimes100?.let { HedgeFormat.priceInput(it) }.orEmpty()) }
    var closed by rememberSaveable { mutableStateOf(startClosed || initial?.closeDate != null) }
    var closeDate by rememberSaveable(stateSaver = LocalDateSaver) { mutableStateOf(initial?.closeDate ?: today) }
    // 只存兩腳加總；舊紀錄或再修改時，淨損益整筆放在賣方欄、買方欄空白（空白當 0）
    var sellPnlText by rememberSaveable { mutableStateOf(initial?.realizedPnl?.toString().orEmpty()) }
    var buyPnlText by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf(initial?.note.orEmpty()) }
    // 結算日：預設進場日後的下一個週三；自己改過（或舊資料已有）就不再跟著進場日變
    var expiryDate by rememberSaveable(stateSaver = LocalDateSaver) {
        mutableStateOf(initial?.expiryDate ?: OptionExpiryDefaults.nextWednesday(initial?.openDate ?: today))
    }
    var expiryEdited by rememberSaveable { mutableStateOf(initial?.expiryDate != null) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    val title = when {
        initial == null -> "新增收租價差"
        startClosed -> "平倉"
        else -> "修改收租價差"
    }

    val input = OptionSpreadInput(
        id = initial?.id ?: 0L,
        openDate = openDate,
        type = type,
        sellStrikeText = sellText,
        buyStrikeText = buyText,
        setsText = setsText,
        premiumText = premiumText,
        closed = closed,
        closeDate = closeDate,
        sellPnlText = sellPnlText,
        buyPnlText = buyPnlText,
        note = note,
        takeProfitDate = initial?.takeProfitDate,
        takeProfitAmount = initial?.takeProfitAmount,
        expiryDate = expiryDate
    )

    InputDialog(
        onDismiss = onDismiss,
        input = input,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HedgeDateField(
                    label = "進場日",
                    date = openDate,
                    onDateChange = {
                        openDate = it
                        if (!expiryEdited) expiryDate = OptionExpiryDefaults.nextWednesday(it)
                    }
                )
                HedgeDateField(
                    label = "結算日",
                    date = expiryDate,
                    onDateChange = { expiryDate = it; expiryEdited = true; error = null }
                )
                HedgeHint(
                    if (initial != null && initial.expiryDate == null) {
                        "這組還沒有結算日，先帶下一個週三，不對再改。"
                    } else {
                        "預設下一個週三；遇到假日延後結算時自己改。"
                    }
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OptionSpreadType.entries.forEach { option ->
                        SelectChip(
                            selected = type == option,
                            onClick = { type = option; error = null },
                            label = { Text(option.label) }
                        )
                    }
                }
                HedgeHint(
                    when (type) {
                        OptionSpreadType.CALL -> "賣低履約價 Call、買高履約價 Call；最大虧損算進風險預算。"
                        OptionSpreadType.PUT -> "賣高履約價 Put、買低履約價 Put；最大虧損只顯示，不算進風險預算。"
                    }
                )
                if (initial == null) {
                    SuggestedSellStrike(type, index, strikeDistanceBp, strikeInterval, onFill = { sellText = it.toString(); error = null })
                }
                HedgeNumberField(value = sellText, onValueChange = { sellText = it; error = null }, label = "賣方履約價")
                HedgeNumberField(value = buyText, onValueChange = { buyText = it; error = null }, label = "買方履約價")
                HedgeNumberField(value = setsText, onValueChange = { setsText = it; error = null }, label = "組數")
                HedgeNumberField(
                    value = premiumText,
                    onValueChange = { premiumText = it; error = null },
                    label = "收到點數（淨權利金）",
                    decimal = true
                )
                SpreadPreview(sellText, buyText, setsText, premiumText, pointValue)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = closed, onCheckedChange = { closed = it; error = null })
                    Text("已平倉（含結算）")
                }
                if (closed) {
                    HedgeDateField(label = "出場日", date = closeDate, onDateChange = { closeDate = it })
                    HedgeNumberField(
                        value = sellPnlText,
                        onValueChange = { sellPnlText = it; error = null },
                        label = "賣方損益（元）",
                        signToggle = true
                    )
                    HedgeNumberField(
                        value = buyPnlText,
                        onValueChange = { buyPnlText = it; error = null },
                        label = "買方損益（元）",
                        signToggle = true
                    )
                    LegPnlSummary(sellPnlText, buyPnlText, editingSavedNet = initial?.realizedPnl != null)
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
            TextButton(onClick = { onConfirm(input) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            Row {
                onDelete?.let { TextButton(onClick = it) { Text("刪除") } }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

/** 兩腳損益下面顯示加總後的淨已實現損益；修改已存的紀錄時說明淨額放在賣方欄 */
@Composable
private fun LegPnlSummary(sellText: String, buyText: String, editingSavedNet: Boolean) {
    val net = HedgeInputParser.legPnlSumOrNull(sellText, buyText)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            if (net == null) "淨已實現損益：—" else "淨已實現損益：${HedgeFormat.signedMoney(net)} 元",
            style = MaterialTheme.typography.bodyMedium
        )
        HedgeHint(
            if (editingSavedNet) {
                "已存的是兩腳加總，先整筆放在賣方欄；要分開就改兩格。"
            } else {
                "抄期貨商兩腳的平倉損益，已扣手續費稅；虧損按 ± 變負數。"
            }
        )
    }
}

/** 新增時：建議的 SC／SP，按「帶入」填進賣方履約價；沒有指數時不顯示，免得多一行字 */
@Composable
private fun SuggestedSellStrike(
    type: OptionSpreadType,
    index: BigDecimal?,
    strikeDistanceBp: Long,
    strikeInterval: Long,
    onFill: (Long) -> Unit
) {
    if (index == null) return
    val suggestion = OptionStrikeSuggestionCalculator.suggest(type, index, strikeDistanceBp, interval = strikeInterval) ?: return
    val name = OptionLegNames.of(type).sell
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text("建議 $name ${suggestion.sellStrike}", style = MaterialTheme.typography.bodyMedium)
            HedgeHint(StrikeSuggestionText.basis(suggestion, index, strikeDistanceBp))
        }
        TextButton(onClick = { onFill(suggestion.sellStrike) }) { Text("帶入") }
    }
}

/** 存檔前預覽寬度、提前平倉門檻、最大虧損／獲利；欄位還沒填好時只顯示提示 */
@Composable
private fun SpreadPreview(sellText: String, buyText: String, setsText: String, premiumText: String, pointValue: Long) {
    val sell = sellText.replace(",", "").trim().toLongOrNull()
    val buy = buyText.replace(",", "").trim().toLongOrNull()
    val sets = setsText.replace(",", "").trim().toLongOrNull()?.takeIf { it > 0L }
    val premium = Times100Parser.parse(premiumText)
    if (sell == null || buy == null || sets == null || premium == null) {
        HedgeHint("填好履約價、組數與收到點數後，會顯示最大虧損與最大獲利。")
        return
    }
    val figures = OptionSpreadCalculator.figures(abs(sell - buy), premium, sets, pointValue)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            "寬度 ${figures.widthPoints} 點，提前平倉門檻 ${HedgeFormat.priceInput(figures.earlyCloseThresholdTimes100)} 點",
            style = MaterialTheme.typography.bodyMedium
        )
        Text(
            "最大虧損 ${HedgeFormat.money(figures.maxLoss)}，最大獲利 ${HedgeFormat.money(figures.maxProfit)}",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
