package com.example.stock.feature.hedge.futures

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.stock.core.ui.component.LocalDateSaver
import com.example.stock.core.ui.component.SelectChip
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
import com.example.stock.core.domain.hedge.calc.FuturesPnlCalculator
import com.example.stock.core.domain.hedge.model.ClosePrefill
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.core.ui.component.jsonSaver
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField
import kotlinx.datetime.LocalDate

// 期貨部位頁用到的對話框。這個檔只有 Composable 函式，沒有類別。

/** 新增／編輯部位。已平倉的部位會多顯示出場欄位 */
@Composable
internal fun FuturesPositionDialog(
    initial: FuturesPositionForm,
    specs: List<FuturesContractSpec>,
    onDismiss: () -> Unit,
    onConfirm: (form: FuturesPositionForm, onResult: (String?) -> Unit) -> Unit
) {
    var form by rememberSaveable(stateSaver = jsonSaver<FuturesPositionForm>()) { mutableStateOf(initial) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    // 卡 31：新增時依契約設定、口數與進場價自動帶入手續費與期交稅；使用者改過的欄位不再覆蓋
    fun update(newForm: FuturesPositionForm) {
        val withFees = if (newForm.isNew) {
            val suggestion = FeeTaxSuggestion.of(
                specs.firstOrNull { it.code == newForm.contractCode }, newForm.lotsText, newForm.openPriceText
            )
            newForm.copy(openFee = newForm.openFee.suggest(suggestion.fee), openTax = newForm.openTax.suggest(suggestion.tax))
        } else {
            newForm
        }
        form = withFees.withDividendSuggestion(specs.firstOrNull { it.code == newForm.contractCode })
        error = null
    }
    val spec = specs.firstOrNull { it.code == form.contractCode }

    InputDialog(
        onDismiss = onDismiss,
        input = form,
        title = { Text(if (initial.editingId == null) "新增期貨部位" else "編輯期貨部位") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    specs.forEach { spec ->
                        SelectChip(
                            selected = form.contractCode == spec.code,
                            onClick = { update(form.copy(contractCode = spec.code)) },
                            label = { Text("${spec.code} ${spec.displayName}") }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectChip(
                        selected = form.side == FuturesSide.SHORT,
                        onClick = { update(form.copy(side = FuturesSide.SHORT)) },
                        label = { Text("空單") }
                    )
                    SelectChip(
                        selected = form.side == FuturesSide.LONG,
                        onClick = { update(form.copy(side = FuturesSide.LONG)) },
                        label = { Text("多單") }
                    )
                }
                HedgeNumberField(
                    value = form.contractMonth,
                    onValueChange = { update(form.copy(contractMonth = it)) },
                    label = "契約月份（yyyyMM）",
                    supportingText = "例如 202612"
                )
                HedgeNumberField(
                    value = form.lotsText,
                    onValueChange = { update(form.copy(lotsText = it)) },
                    label = "口數"
                )
                HedgeDateField(
                    label = "進場日",
                    date = form.openDate,
                    onDateChange = { update(form.copy(openDate = it)) }
                )
                HedgeNumberField(
                    value = form.openPriceText,
                    onValueChange = { update(form.copy(openPriceText = it)) },
                    label = "進場價",
                    decimal = true
                )
                if (form.isNew) {
                    HedgeNumberField(
                        value = form.openFee.text,
                        onValueChange = { update(form.copy(openFee = form.openFee.typed(it))) },
                        label = "進場手續費（元）",
                        supportingText = "依契約設定的每口手續費帶入，可以改"
                    )
                    HedgeNumberField(
                        value = form.openTax.text,
                        onValueChange = { update(form.copy(openTax = form.openTax.typed(it))) },
                        label = "進場期交稅（元）",
                        supportingText = "價格 × 乘數 × 口數 × 稅率，四捨五入；和對帳單差 1 元時請改"
                    )
                } else {
                    HedgeNumberField(
                        value = form.openFee.text,
                        onValueChange = { update(form.copy(openFee = form.openFee.typed(it))) },
                        label = "進場手續費＋稅（元）",
                        supportingText = "以對帳單為準，沒填當作 0"
                    )
                    RecalculateButton(FeeTaxSuggestion.of(spec, form.lotsText, form.openPriceText).total) {
                        update(form.copy(openFee = FeeTaxField(it.toString(), edited = true)))
                    }
                }
                if (form.isClosed) {
                    HedgeDateField(
                        label = "出場日",
                        date = form.closeDate ?: form.openDate,
                        onDateChange = { update(form.copy(closeDate = it)) }
                    )
                    HedgeNumberField(
                        value = form.closePriceText,
                        onValueChange = { update(form.copy(closePriceText = it)) },
                        label = "出場價",
                        decimal = true
                    )
                    HedgeNumberField(
                        value = form.closeFeeText,
                        onValueChange = { update(form.copy(closeFeeText = it)) },
                        label = "出場手續費＋稅（元）"
                    )
                    RecalculateButton(FeeTaxSuggestion.of(spec, form.lotsText, form.closePriceText).total) {
                        update(form.copy(closeFeeText = it.toString()))
                    }
                }
                DividendFields(form = form, onChange = { update(it) })
                OutlinedTextField(
                    value = form.note,
                    onValueChange = { update(form.copy(note = it)) },
                    label = { Text("備註") },
                    modifier = Modifier.fillMaxWidth()
                )
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(form) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/** 平倉：可以只平一部分口數（會拆成兩列） */
@Composable
internal fun ClosePositionDialog(
    position: FuturesPosition,
    prefill: ClosePrefill,
    spec: FuturesContractSpec?,
    onDismiss: () -> Unit,
    onConfirm: (
        lotsText: String,
        date: LocalDate,
        priceText: String,
        feeText: String,
        taxText: String,
        onResult: (String?) -> Unit
    ) -> Unit
) {
    var lotsText by rememberSaveable { mutableStateOf(position.lots.toString()) }
    // 預設今天；已過結算日的部位預帶結算日與最後抓到的期交所價格（雜項 21）。都可以直接改
    var date by rememberSaveable(stateSaver = LocalDateSaver) { mutableStateOf(prefill.date) }
    var priceText by rememberSaveable { mutableStateOf(prefill.priceTimes100?.let { HedgeFormat.priceInput(it) } ?: "") }
    // 卡 31：依契約設定、平倉口數與出場價自動帶入，使用者改過的欄位不再覆蓋
    val initialSuggestion = FeeTaxSuggestion.of(spec, position.lots.toString(), priceText)
    var fee by rememberSaveable(stateSaver = jsonSaver<FeeTaxField>()) { mutableStateOf(FeeTaxField().suggest(initialSuggestion.fee)) }
    var tax by rememberSaveable(stateSaver = jsonSaver<FeeTaxField>()) { mutableStateOf(FeeTaxField().suggest(initialSuggestion.tax)) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    fun refreshSuggestion(newLots: String, newPrice: String) {
        val suggestion = FeeTaxSuggestion.of(spec, newLots, newPrice)
        fee = fee.suggest(suggestion.fee)
        tax = tax.suggest(suggestion.tax)
    }

    InputDialog(
        onDismiss = onDismiss,
        input = listOf(lotsText, date, priceText, fee.text, tax.text),
        title = { Text("平倉 ${position.contractCode} ${HedgeFormat.contractMonth(position.contractMonth)}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HedgeHint("未平倉 ${position.lots} 口。只平一部分時，這筆會拆成「已平倉」與「剩下」兩列，進場手續費稅依口數比例分攤。")
                if (prefill.isExpired) {
                    HedgeHint(
                        if (prefill.priceTimes100 != null) {
                            "已過結算日：出場日帶預估結算日、出場價帶這個月份最後一次抓到的期交所價格，請對照對帳單修改。"
                        } else {
                            "已過結算日：出場日帶預估結算日；這個月份沒有抓過期交所價格，請自己填出場價。"
                        }
                    )
                }
                HedgeNumberField(
                    value = lotsText,
                    onValueChange = { lotsText = it; error = null; refreshSuggestion(it, priceText) },
                    label = "平倉口數"
                )
                HedgeDateField(label = "出場日", date = date, onDateChange = { date = it; error = null })
                HedgeNumberField(
                    value = priceText,
                    onValueChange = { priceText = it; error = null; refreshSuggestion(lotsText, it) },
                    label = "出場價",
                    decimal = true
                )
                HedgeNumberField(
                    value = fee.text,
                    onValueChange = { fee = fee.typed(it); error = null },
                    label = "出場手續費（元）",
                    supportingText = "依契約設定的每口手續費帶入，可以改"
                )
                HedgeNumberField(
                    value = tax.text,
                    onValueChange = { tax = tax.typed(it); error = null },
                    label = "出場期交稅（元）",
                    supportingText = "價格 × 乘數 × 口數 × 稅率，四捨五入；和對帳單差 1 元時請改"
                )
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(lotsText, date, priceText, fee.text, tax.text) { error = it } }) { Text("平倉") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/** 編輯既有部位時，把「手續費＋稅」改成依契約設定重算的值（卡 31）；算不出來時不顯示 */
@Composable
private fun RecalculateButton(total: Long?, onApply: (Long) -> Unit) {
    if (total == null) return
    TextButton(onClick = { onApply(total) }) { Text("依設定重算（${HedgeFormat.money(total)}）") }
}

/** 輸入某個「契約＋月份」的手動現價；同月份的多筆部位共用 */
@Composable
internal fun ManualPriceDialog(
    contractCode: String,
    contractMonth: String,
    currentPriceTimes100: Long?,
    onDismiss: () -> Unit,
    onClear: () -> Unit,
    onConfirm: (priceText: String, onResult: (String?) -> Unit) -> Unit
) {
    var priceText by rememberSaveable {
        mutableStateOf(currentPriceTimes100?.let { HedgeFormat.price(it).replace(",", "") }.orEmpty())
    }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    InputDialog(
        onDismiss = onDismiss,
        input = priceText,
        title = { Text("$contractCode ${HedgeFormat.contractMonth(contractMonth)} 現價") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HedgeNumberField(
                    value = priceText,
                    onValueChange = { priceText = it; error = null },
                    label = "手動現價",
                    decimal = true
                )
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(priceText) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            Row {
                if (currentPriceTimes100 != null) {
                    TextButton(onClick = onClear) { Text("清除") }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )
}

/**
 * 除息（2026-12-15）：部位跨過除息日時，期交所在除息當天把「配息 × 乘數 × 口數」從空方權益數扣掉、加給多方。
 * 填每股配息會照這個契約的乘數和口數幫忙算；也可以直接照對帳單填金額。
 */
@Composable
private fun DividendFields(form: FuturesPositionForm, onChange: (FuturesPositionForm) -> Unit) {
    val isShort = form.side == FuturesSide.SHORT
    HedgeNumberField(
        value = form.dividendPerShareText,
        onValueChange = { onChange(form.copy(dividendPerShareText = it)) },
        label = "每股配息（遇到除息才填）",
        decimal = true,
        supportingText = "例如 0.6，會乘上乘數和口數算出下面的金額"
    )
    HedgeNumberField(
        // 直接改金額時清掉每股配息，免得又被算的蓋掉
        value = form.dividendText,
        onValueChange = { onChange(form.copy(dividendText = it, dividendPerShareText = "")) },
        label = if (isShort) "除息扣款（元）" else "除息入帳（元）",
        supportingText = if (isShort) {
            "除息當天從權益數扣的錢，會從這筆損益扣掉；以對帳單為準"
        } else {
            "除息當天加進權益數的錢，會加進這筆損益；以對帳單為準"
        }
    )
}

/** 填了每股配息、口數也合法時，用契約乘數算出除息金額 */
private fun FuturesPositionForm.withDividendSuggestion(spec: FuturesContractSpec?): FuturesPositionForm {
    if (spec == null || dividendPerShareText.isBlank()) return this
    val perShare = dividendPerShareText.trim().toBigDecimalOrNull()?.takeIf { it.signum() > 0 } ?: return this
    val lots = lotsText.trim().toLongOrNull()?.takeIf { it > 0L } ?: return this
    return copy(dividendText = FuturesPnlCalculator.dividendAdjustment(perShare, spec.multiplier, lots).toString())
}
