package com.example.stock.feature.hedge.debt

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.example.stock.core.ui.component.SelectChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.example.stock.core.domain.debt.BalanceCorrection
import com.example.stock.core.domain.debt.DebtCalculator
import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.debt.DebtValidator
import com.example.stock.core.domain.debt.InterestMethod
import com.example.stock.core.domain.debt.PledgeCalculator
import com.example.stock.core.domain.debt.PledgeCompany
import com.example.stock.core.domain.debt.PledgeRatioMode
import com.example.stock.core.domain.debt.PrincipalChange
import com.example.stock.core.domain.debt.RateChange
import com.example.stock.core.ui.component.dialog.InputDialog
import com.example.stock.core.ui.component.jsonSaver
import com.example.stock.feature.hedge.common.HedgeDateField
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * 新增／修改一筆質押或貸款（2026-12-18）。
 *
 * @param companies 可以選的質押公司
 * @param typeEditable 新增時可以選質押或貸款；修改、或在某家公司下面新增時固定
 * @param isNew 新增時選公司會帶入那家的預設年利率；修改時利率不動
 * @param onAddCompany 在這裡直接新增公司；成功後自動選它
 * @param onDelete 修改時才有：刪除這筆（呼叫端先跳確認）
 */
@Composable
fun DebtDialog(
    title: String,
    initial: DebtForm,
    today: LocalDate,
    companies: List<PledgeCompany>,
    typeEditable: Boolean,
    isNew: Boolean,
    onAddCompany: (form: PledgeCompanyForm, onError: (String?) -> Unit, onSaved: (PledgeCompany) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onDelete: (() -> Unit)? = null,
    onConfirm: (form: DebtForm, onResult: (String?) -> Unit) -> Unit
) {
    var form by rememberSaveable(stateSaver = jsonSaver<DebtForm>()) { mutableStateOf(initial) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    fun update(next: DebtForm) {
        form = next
        error = null
    }
    var addingCompany by rememberSaveable { mutableStateOf(false) }
    fun selectCompany(company: PledgeCompany) {
        update(form.withCompany(company, previous = companies.firstOrNull { it.id == form.companyId }, isNew = isNew))
    }
    val isPledge = form.type == DebtType.PLEDGE
    val noLoan = isPledge && form.collateralOnly
    val selectedCompany = companies.firstOrNull { it.id == form.companyId }

    InputDialog(
        onDismiss = onDismiss,
        input = form,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (typeEditable) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DebtType.entries.forEach { option ->
                            SelectChip(
                                selected = form.type == option,
                                onClick = { update(form.withType(option)) },
                                label = { Text(option.label) }
                            )
                        }
                    }
                } else {
                    Text(form.type.label, style = MaterialTheme.typography.titleSmall)
                }
                HedgeHint(
                    if (noLoan) {
                        "只把股票壓進去、沒有借款：不算負債也沒有利息，會拉高這家的整合維持率。借款還清但股票還押著時，也選這個。"
                    } else if (isPledge) {
                        "股票質押：利息從借款日起每天算，沒繳就累計進負債。還一部分或再借時，直接改借款金額。"
                    } else {
                        "信貸、學貸、親友借款等固定利率的貸款：撥款日之後每月同一天繳一期，剩餘本金照攤還自動算。"
                    }
                )
                if (isPledge) {
                    PledgeCompanyPicker(
                        companies = companies,
                        selectedId = form.companyId,
                        onSelect = ::selectCompany,
                        onAdd = { addingCompany = true }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(false to "有借款", true to "只補擔保品").forEach { (option, label) ->
                            SelectChip(
                                selected = form.collateralOnly == option,
                                onClick = { update(form.withCollateralOnly(option, selectedCompany)) },
                                label = { Text(label) }
                            )
                        }
                    }
                    if (noLoan && selectedCompany?.ratioMode == PledgeRatioMode.SEPARATE) {
                        HedgeHint("「${selectedCompany.name}」選的是「單筆」，擔保品不會拉高其他筆的維持率；要一起算，把公司改成「整合」。")
                    }
                } else {
                    OutlinedTextField(
                        value = form.name,
                        onValueChange = { update(form.copy(name = it)) },
                        label = { Text("名稱") },
                        placeholder = { Text("例如 學貸、信貸") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (!noLoan) {
                    HedgeNumberField(
                        value = form.principalText,
                        onValueChange = { update(form.copy(principalText = it)) },
                        label = if (isPledge) "目前借款金額（元）" else "原始本金（元）"
                    )
                }
                if (form.principalEdited && today >= form.startDate) PrincipalEditSection(form, today, onChange = ::update)
                if (!noLoan) {
                    HedgeNumberField(
                        value = form.rateText,
                        onValueChange = { update(form.copy(rateText = it)) },
                        label = when {
                            form.rateChanges.isEmpty() -> "年利率（%）"
                            isPledge -> "借款時年利率（%）"
                            else -> "撥款時年利率（%）"
                        },
                        decimal = true,
                        supportingText = "例如 2.4 或 0.775（最多四位小數）；不算利息填 0；之後利率變了在下面新增調整"
                    )
                }
                HedgeDateField(
                    label = if (noLoan) "質押日" else if (isPledge) "借款日" else "撥款日",
                    date = form.startDate,
                    onDateChange = { update(form.copy(startDate = it)) }
                )
                if (isPledge) {
                    OutlinedTextField(
                        value = form.symbolText,
                        onValueChange = { update(form.copy(symbolText = it)) },
                        label = { Text(if (noLoan) "質押股票代號" else "質押股票代號（選填）") },
                        placeholder = { Text("例如 0050") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    HedgeNumberField(
                        value = form.sharesText,
                        onValueChange = { update(form.copy(sharesText = it)) },
                        label = if (noLoan) "質押股數（1 張 = 1000 股）" else "質押股數（選填，1 張 = 1000 股）",
                        supportingText = if (noLoan) null else "代號和股數都填，才算得出維持率"
                    )
                    if (form.hasPledgeInterest) {
                        RateChangesSection(
                            type = DebtType.PLEDGE,
                            changes = form.rateChanges,
                            startDate = form.startDate,
                            today = today,
                            draft = form.rateChangeDraft,
                            onChange = { changes, draft -> update(form.copy(rateChanges = changes, rateChangeDraft = draft)) }
                        )
                        CorrectionsSection(
                            type = DebtType.PLEDGE,
                            corrections = form.balanceCorrections,
                            startDate = form.startDate,
                            today = today,
                            draft = form.correctionDraft,
                            onChange = { corrections, draft ->
                                update(form.copy(balanceCorrections = corrections, correctionDraft = draft))
                            }
                        )
                        PrincipalChangesSection(
                            changes = form.principalChanges,
                            onChange = { update(form.copy(principalChanges = it)) }
                        )
                    }
                } else {
                    HedgeNumberField(
                        value = form.termText,
                        onValueChange = { update(form.copy(termText = it)) },
                        label = "期數（月，選填）",
                        supportingText = "例如 7 年填 84；沒有約定期數可以留空"
                    )
                    HedgeNumberField(
                        value = form.paymentText,
                        onValueChange = { update(form.copy(paymentText = it)) },
                        label = "月付金（元，選填）",
                        supportingText = "留空就用期數算；和銀行通知單不同時填銀行的數字"
                    )
                    Text("利息算法", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        InterestMethod.entries.forEach { option ->
                            SelectChip(
                                selected = form.interestMethod == option,
                                onClick = { update(form.copy(interestMethod = option)) },
                                label = { Text(option.label) }
                            )
                        }
                    }
                    HedgeHint(
                        when (form.interestMethod) {
                            InterestMethod.MONTHLY -> "每期利息 = 剩餘本金 × 年利率 ÷ 12，每期一樣。"
                            InterestMethod.ACTUAL_DAYS -> "每期利息 = 剩餘本金 × 年利率 ÷ 365 × 上次繳款日到這次的天數，大月利息多一點、二月少一點。"
                        }
                    )
                    RateChangesSection(
                        type = DebtType.LOAN,
                        changes = form.rateChanges,
                        startDate = form.startDate,
                        today = today,
                        draft = form.rateChangeDraft,
                        onChange = { changes, draft -> update(form.copy(rateChanges = changes, rateChangeDraft = draft)) }
                    )
                    CorrectionsSection(
                        type = DebtType.LOAN,
                        corrections = form.balanceCorrections,
                        startDate = form.startDate,
                        today = today,
                        draft = form.correctionDraft,
                        onChange = { corrections, draft ->
                            update(form.copy(balanceCorrections = corrections, correctionDraft = draft))
                        }
                    )
                }
                OutlinedTextField(
                    value = form.note,
                    onValueChange = { update(form.copy(note = it)) },
                    label = { Text("備註") },
                    modifier = Modifier.fillMaxWidth()
                )
                DebtPreview(form, today)
                error?.let { HedgeHint(it, isError = true) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(form) { error = it } }) { Text("儲存") }
        },
        dismissButton = {
            Row {
                onDelete?.let { TextButton(onClick = it) { Text("刪除") } }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        }
    )

    if (addingCompany) {
        PledgeCompanyDialog(
            title = "新增質押公司",
            initial = PledgeCompanyForm(),
            onDismiss = { addingCompany = false },
            onConfirm = { companyForm, onResult ->
                onAddCompany(companyForm, onResult) { company ->
                    addingCompany = false
                    selectCompany(company)
                }
            }
        )
    }
}

/** 選質押公司（2026-12-23）：列出記過的公司，最後一個是新增 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PledgeCompanyPicker(
    companies: List<PledgeCompany>,
    selectedId: Long?,
    onSelect: (PledgeCompany) -> Unit,
    onAdd: () -> Unit
) {
    Column {
        Text("質押公司", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            companies.forEach { company ->
                SelectChip(
                    selected = company.id == selectedId,
                    onClick = { onSelect(company) },
                    label = { Text(company.name) }
                )
            }
            TextButton(onClick = onAdd) { Text("＋ 新增公司") }
        }
        if (companies.isEmpty()) HedgeHint("還沒有質押公司，先新增一家。")
    }
}

/** 填到一半就先算給你看，方便和銀行的數字對；還沒填好時不顯示。利率調整、本金校正填到一半時先不算那筆 */
@Composable
private fun DebtPreview(form: DebtForm, today: LocalDate) {
    val record = previewRecord(form, today) ?: previewRecord(form.withoutDrafts(), today) ?: return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        when (record.type) {
            DebtType.PLEDGE -> {
                if (!record.isCollateralOnly) {
                    Text(
                        "每月利息約 ${HedgeFormat.money(DebtCalculator.pledgeMonthlyInterest(record, today))}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                if (form.hasPledgeInterest && today >= record.startDate) {
                    Text(
                        "到今天未付利息 ${HedgeFormat.money(PledgeCalculator.statusOn(record, today).accruedInterest)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            DebtType.LOAN -> {
                val status = DebtCalculator.loanStatus(record, today)
                val payment = status.payment
                Text(
                    when {
                        payment == null -> "沒有期數也沒有月付金：剩餘一直算本金"
                        record.rateChanges.isEmpty() -> "月付金 ${HedgeFormat.money(payment)}"
                        else -> "現在年利率 ${ratePercent(status.annualRatePpm)}、月付金 ${HedgeFormat.money(payment)}"
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "今天剩餘本金 ${HedgeFormat.money(DebtCalculator.remainingBalance(record, today))}" +
                        "（已繳 ${status.paymentsMade} 期）",
                    style = MaterialTheme.typography.bodyMedium
                )
                DebtCalculator.payoffDate(record)?.let {
                    Text("預計 $it 繳完", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

private fun previewRecord(form: DebtForm, today: LocalDate): DebtRecord? = try {
    DebtValidator.normalize(form.parse(today = today))
} catch (e: IllegalArgumentException) {
    // HedgeInputException 也是 IllegalArgumentException
    null
}

/** 修改質押的借款金額時（2026-12-24）：問是還款／再借（之前的利息照舊），還是更正填錯的（利息重算） */
@Composable
private fun PrincipalEditSection(form: DebtForm, today: LocalDate, onChange: (DebtForm) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("為什麼改借款金額？", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(false to "還款或再借", true to "更正填錯的").forEach { (option, label) ->
                SelectChip(
                    selected = form.principalIsFix == option,
                    onClick = { onChange(form.copy(principalIsFix = option)) },
                    label = { Text(label) }
                )
            }
        }
        if (form.principalIsFix) {
            HedgeHint("之前的利息會用新的金額重算。")
        } else {
            HedgeDateField(
                label = "從哪天起",
                date = form.principalChangeDate ?: today,
                onDateChange = { onChange(form.copy(principalChangeDate = it)) }
            )
            HedgeHint("這天之前的利息照原本的 ${HedgeFormat.money(form.savedPrincipal ?: 0L)} 算，這天起用新的金額。")
        }
    }
}

/** 質押還款、再借的紀錄（2026-12-24）：改借款金額時自動多一筆，記錯了可以刪；沒有時不顯示 */
@Composable
private fun PrincipalChangesSection(changes: List<PrincipalChange>, onChange: (List<PrincipalChange>) -> Unit) {
    if (changes.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("還款、再借紀錄", style = MaterialTheme.typography.titleSmall)
        changes.forEach { change ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${change.date} 之前借 ${HedgeFormat.money(change.before)}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { onChange(changes - change) }) { Text("刪除") }
            }
        }
        HedgeHint("只用來算之前的利息；刪掉一筆，那段利息會改用後來的金額算。")
    }
}

/**
 * 利率調整清單（貸款 2026-12-20，質押 2026-12-24）：每筆可以刪，按「新增利率調整」填生效日、新利率；
 * 貸款還可以填月付金（選填）。
 * 只改對話框裡的表單，按「儲存」才存。
 *
 * @param draft 正在填的那筆，放在表單裡（2026-12-23）：沒按「加入」就按「儲存」也會一起存
 */
@Composable
private fun RateChangesSection(
    type: DebtType,
    changes: List<RateChange>,
    startDate: LocalDate,
    today: LocalDate,
    draft: RateChangeForm?,
    onChange: (changes: List<RateChange>, draft: RateChangeForm?) -> Unit
) {
    var draftError by rememberSaveable { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("利率調整", style = MaterialTheme.typography.titleSmall)
        if (changes.isEmpty()) {
            HedgeHint("還沒有調整，整段都用上面的年利率。")
        }
        changes.forEach { change ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (type == DebtType.PLEDGE) {
                        "${change.effectiveDate} 起 ${ratePercent(change.annualRatePpm)}"
                    } else {
                        "${change.effectiveDate} 起 ${ratePercent(change.annualRatePpm)}，月付金" +
                            (change.monthlyPayment?.let { " ${HedgeFormat.money(it)}" } ?: "自動算")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { onChange(changes - change, draft) }) { Text("刪除") }
            }
        }
        if (draft == null) {
            OutlinedButton(
                onClick = {
                    onChange(changes, RateChangeForm(effectiveDate = maxOf(today, startDate.plus(DatePeriod(days = 1)))))
                    draftError = null
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("新增利率調整") }
        } else {
            fun updateDraft(next: RateChangeForm) {
                onChange(changes, next)
                draftError = null
            }
            HedgeDateField(
                label = "生效日",
                date = draft.effectiveDate,
                onDateChange = { updateDraft(draft.copy(effectiveDate = it)) }
            )
            HedgeNumberField(
                value = draft.rateText,
                onValueChange = { updateDraft(draft.copy(rateText = it)) },
                label = "新的年利率（%）",
                decimal = true
            )
            if (type == DebtType.PLEDGE) {
                HedgeHint("從生效日那天起每天用新利率算，之前的利息不變。")
            } else {
                HedgeNumberField(
                    value = draft.paymentText,
                    onValueChange = { updateDraft(draft.copy(paymentText = it)) },
                    label = "調整後的月付金（元，選填）",
                    supportingText = "留空就用剩餘本金和剩下的期數重算；和銀行通知單不同時填銀行的數字"
                )
                HedgeHint("繳款日在生效日之後的那一期開始用新利率，不按天數拆算。")
            }
            draftError?.let { HedgeHint(it, isError = true) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = {
                        try {
                            onChange(changes.withRateChange(draft.parse(startDate)), null)
                        } catch (e: IllegalArgumentException) {
                            // HedgeInputException 也是 IllegalArgumentException
                            draftError = e.message
                        }
                    }
                ) { Text("加入") }
                TextButton(onClick = { onChange(changes, null) }) { Text("取消") }
            }
        }
    }
}

/**
 * 校正清單。貸款（2026-12-22）：銀行顯示的剩餘本金，每一期都可以填一筆，那天以前到期的期數算已繳，從校正的數字接著往下算。
 * 質押（2026-12-24）：券商顯示的未付利息，從那天起接著每天累計；繳掉了填 0。
 * 只改對話框裡的表單，按「儲存」才存。
 *
 * @param draft 正在填的那筆，放在表單裡（2026-12-23）：沒按「加入」就按「儲存」也會一起存
 */
@Composable
private fun CorrectionsSection(
    type: DebtType,
    corrections: List<BalanceCorrection>,
    startDate: LocalDate,
    today: LocalDate,
    draft: CorrectionForm?,
    onChange: (corrections: List<BalanceCorrection>, draft: CorrectionForm?) -> Unit
) {
    val isPledge = type == DebtType.PLEDGE
    val name = if (isPledge) "未付利息校正" else "剩餘本金校正"
    var draftError by rememberSaveable { mutableStateOf<String?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(name, style = MaterialTheme.typography.titleSmall)
        if (corrections.isEmpty()) {
            HedgeHint(
                if (isPledge) {
                    "還沒有校正，利息從借款日起每天累計。繳了利息、或和券商的數字不一樣時可以校正。"
                } else {
                    "還沒有校正，剩餘本金照攤還自己算。和銀行的數字不一樣時可以校正。"
                }
            )
        }
        corrections.forEach { correction ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${correction.date} ${if (isPledge) "未付利息" else "剩"} ${HedgeFormat.money(correction.balance)}",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { onChange(corrections - correction, draft) }) { Text("刪除") }
            }
        }
        if (draft == null) {
            OutlinedButton(
                onClick = {
                    onChange(corrections, CorrectionForm(date = maxOf(today, startDate)))
                    draftError = null
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("新增$name") }
        } else {
            fun updateDraft(next: CorrectionForm) {
                onChange(corrections, next)
                draftError = null
            }
            HedgeDateField(
                label = "日期",
                date = draft.date,
                onDateChange = { updateDraft(draft.copy(date = it)) }
            )
            HedgeNumberField(
                value = draft.balanceText,
                onValueChange = { updateDraft(draft.copy(balanceText = it)) },
                label = if (isPledge) "券商顯示的未付利息（元），繳掉了填 0" else "銀行顯示的剩餘本金（元）"
            )
            HedgeHint(
                if (isPledge) "從這天起接著每天累計，之前的不再算。" else "這天以前（含當天）到期的期數算已繳，之後從這個數字接著算。"
            )
            draftError?.let { HedgeHint(it, isError = true) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = {
                        try {
                            onChange(corrections.withCorrection(draft.parse(startDate, type)), null)
                        } catch (e: IllegalArgumentException) {
                            // HedgeInputException 也是 IllegalArgumentException
                            draftError = e.message
                        }
                    }
                ) { Text("加入") }
                TextButton(onClick = { onChange(corrections, null) }) { Text("取消") }
            }
        }
    }
}
