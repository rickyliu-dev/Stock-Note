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
import com.example.stock.core.domain.hedge.calc.OptionExpiryKindResolver
import com.example.stock.core.domain.hedge.calc.OptionSpreadCalculator
import com.example.stock.core.domain.hedge.calc.OptionStrikeSuggestionCalculator
import com.example.stock.core.domain.hedge.calc.Times100Parser
import com.example.stock.core.domain.hedge.model.OptionExpiryKind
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
 * @param config 選擇權設定：每點金額（預覽）、每口手續費（照種類帶入）、履約價距離幅度和間距（建議 SC／SP）
 * @param onDelete 修改時才有：刪除這筆（呼叫端先跳確認）
 * @param index 加權指數；新增時用來建議 SC／SP，按一下帶入賣方履約價（2026-12-15）
 */
@Composable
fun OptionSpreadDialog(
    initial: OptionSpread?,
    today: LocalDate,
    startClosed: Boolean,
    config: OptionRentConfig,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    index: BigDecimal? = null,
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
    // 種類跟著結算日自動選；放假順延、自己選過的（和日期看起來不一樣）就不再跟著變
    var kind by rememberSaveable { mutableStateOf(initial?.entry?.kind ?: OptionExpiryKindResolver.resolve(expiryDate)) }
    var kindEdited by rememberSaveable {
        mutableStateOf(initial?.entry != null && initial.entry.kind != initial.expiryDate?.let(OptionExpiryKindResolver::resolve))
    }
    var sellPremiumText by rememberSaveable {
        mutableStateOf(initial?.entry?.let { HedgeFormat.priceInput(it.sellPremiumTimes100) }.orEmpty())
    }
    var buyPremiumText by rememberSaveable {
        mutableStateOf(initial?.entry?.let { HedgeFormat.priceInput(it.buyPremiumTimes100) }.orEmpty())
    }
    var feeText by rememberSaveable {
        mutableStateOf((initial?.entry?.feePerLot ?: kind?.let(config::feePerLot))?.toString().orEmpty())
    }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    // 種類真的換了才帶新的手續費，自己改過的金額不會被蓋掉
    fun changeKind(newKind: OptionExpiryKind?) {
        if (newKind == kind) return
        kind = newKind
        feeText = newKind?.let(config::feePerLot)?.toString().orEmpty()
    }

    fun changeExpiry(date: LocalDate) {
        expiryDate = date
        if (!kindEdited) changeKind(OptionExpiryKindResolver.resolve(date))
    }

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
        expiryDate = expiryDate,
        sellPremiumText = sellPremiumText,
        buyPremiumText = buyPremiumText,
        expiryKind = kind,
        feeText = feeText,
        entryOptional = initial != null && initial.entry == null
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
                        if (!expiryEdited) changeExpiry(OptionExpiryDefaults.nextWednesday(it))
                    }
                )
                HedgeDateField(
                    label = "結算日",
                    date = expiryDate,
                    onDateChange = { changeExpiry(it); expiryEdited = true; error = null }
                )
                HedgeHint(
                    if (initial != null && initial.expiryDate == null) {
                        "這組還沒有結算日，先帶下一個週三，不對再改。"
                    } else {
                        "預設下一個週三；遇到假日延後結算時自己改。"
                    }
                )
                OptionKindChips(selected = kind, onSelect = { changeKind(it); kindEdited = true; error = null })
                when {
                    input.keepsNetOnly -> HedgeHint("補填下面兩腳的點數時，種類才會存起來。")
                    kind == null -> HedgeHint("結算日不是週三或週五，可能是放假順延，請選原本是哪一種。", isError = true)
                    else -> HedgeHint("照結算日自動選，第三個週三算月選；放假順延對不上時自己改。")
                }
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
                    SuggestedSellStrike(type, index, config, onFill = { sellText = it.toString(); error = null })
                }
                HedgeNumberField(value = sellText, onValueChange = { sellText = it; error = null }, label = "賣方履約價")
                HedgeNumberField(value = buyText, onValueChange = { buyText = it; error = null }, label = "買方履約價")
                HedgeNumberField(value = setsText, onValueChange = { setsText = it; error = null }, label = "組數")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HedgeNumberField(
                        value = sellPremiumText,
                        onValueChange = { sellPremiumText = it; error = null },
                        label = "賣方點數",
                        decimal = true,
                        modifier = Modifier.weight(1f)
                    )
                    HedgeNumberField(
                        value = buyPremiumText,
                        onValueChange = { buyPremiumText = it; error = null },
                        label = "買方點數",
                        decimal = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (input.keepsNetOnly) {
                    HedgeHint("這組以前只記收到點數。補填兩腳的點數，最大獲利就會扣掉手續費和稅；不補就照舊。")
                    HedgeNumberField(
                        value = premiumText,
                        onValueChange = { premiumText = it; error = null },
                        label = "收到點數（淨權利金）",
                        decimal = true
                    )
                } else {
                    HedgeNumberField(
                        value = feeText,
                        onValueChange = { feeText = it; error = null },
                        label = "每口手續費（元）",
                        supportingText = "照種類從設定帶入；在這裡改只影響這組"
                    )
                }
                SpreadPreview(input, config.pointValue)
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
    config: OptionRentConfig,
    onFill: (Long) -> Unit
) {
    if (index == null) return
    val suggestion = OptionStrikeSuggestionCalculator.suggest(type, index, config.strikeDistanceBp, interval = config.strikeIntervalPoints) ?: return
    val name = OptionLegNames.of(type).sell
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text("建議 $name ${suggestion.sellStrike}", style = MaterialTheme.typography.bodyMedium)
            HedgeHint(StrikeSuggestionText.basis(suggestion, index, config.strikeDistanceBp))
        }
        TextButton(onClick = { onFill(suggestion.sellStrike) }) { Text("帶入") }
    }
}

/** 週三選／週五選／月選；[selected] 是 null 時都沒選 */
@Composable
internal fun OptionKindChips(selected: OptionExpiryKind?, onSelect: (OptionExpiryKind) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OptionExpiryKind.entries.forEach { option ->
            SelectChip(selected = selected == option, onClick = { onSelect(option) }, label = { Text(option.label) })
        }
    }
}

/** 存檔前預覽收到點數、寬度、提前平倉門檻、最大虧損／獲利；欄位還沒填好時只顯示提示 */
@Composable
private fun SpreadPreview(input: OptionSpreadInput, pointValue: Long) {
    val sell = input.sellStrikeText.replace(",", "").trim().toLongOrNull()
    val buy = input.buyStrikeText.replace(",", "").trim().toLongOrNull()
    val sets = input.setsText.replace(",", "").trim().toLongOrNull()?.takeIf { it > 0L }
    val entry = OptionEntryInput.parseOrNull(input.sellPremiumText, input.buyPremiumText, input.expiryKind, input.feeText)
    val premium = if (input.keepsNetOnly) Times100Parser.parse(input.premiumText) else entry?.netPremiumTimes100
    if (sell == null || buy == null || sets == null || premium == null) {
        HedgeHint("填好履約價、組數與兩腳點數後，會顯示最大虧損與最大獲利。")
        return
    }
    if (premium <= 0L) {
        HedgeHint("賣方點數要比買方點數高。", isError = true)
        return
    }
    val figures = OptionSpreadCalculator.figures(abs(sell - buy), premium, sets, pointValue, entry)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("收到 ${HedgeFormat.priceInput(premium)} 點，寬度 ${figures.widthPoints} 點", style = MaterialTheme.typography.bodyMedium)
        Text(
            "提前平倉門檻 ${HedgeFormat.priceInput(figures.earlyCloseThresholdTimes100)} 點，最大虧損 ${HedgeFormat.money(figures.maxLoss)}",
            style = MaterialTheme.typography.bodyMedium
        )
        Text(OptionProfitText.line(figures), style = MaterialTheme.typography.bodyMedium)
    }
}
