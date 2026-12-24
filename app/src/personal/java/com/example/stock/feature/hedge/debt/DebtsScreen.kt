package com.example.stock.feature.hedge.debt

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.debt.InterestMethod
import com.example.stock.core.domain.debt.PledgeAlertLevel
import com.example.stock.core.domain.debt.PledgeCompany
import com.example.stock.core.domain.debt.PledgeRatioMode
import com.example.stock.core.ui.component.SelectChip
import com.example.stock.feature.hedge.common.HedgeConfirmDialog
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeSectionCard
import java.util.Locale

private val WatchColor = Color(0xFFF9A825)
private val TopUpColor = Color(0xFFE53935)

/**
 * 資產頁的「負債」分頁內容（2026-12-18，只有 Pro）：記質押和貸款，「整體資產」分頁會扣掉它們算淨值。
 * 外框（標題、新增鈕、右上角提醒線設定）在 AssetScreen。
 *
 * @param adding 是否開著新增對話框（新增鈕在外框）
 * @param editingThresholds 是否開著維持率提醒線對話框（齒輪在外框）
 */
@Composable
fun DebtsContent(
    padding: PaddingValues,
    adding: Boolean,
    onAddingChange: (Boolean) -> Unit,
    editingThresholds: Boolean,
    onEditingThresholdsChange: (Boolean) -> Unit,
    viewModel: DebtsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // 記 id 不記整筆：App 在背景被收掉再回來時，修改中的對話框才開得回來
    var editingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmDelete by remember { mutableStateOf<DebtRow?>(null) }
    // 修改中的質押公司 id；0 = 新增（2026-12-23）
    var companyDialogId by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmDeleteCompany by remember { mutableStateOf<PledgeCompany?>(null) }
    // 正在哪家公司下面新增質押
    var addingPledgeTo by rememberSaveable { mutableStateOf<Long?>(null) }

    if (!uiState.isLoaded) {
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(padding)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        HedgeSectionCard(title = "合計") {
            HedgeLabelValue("負債合計", HedgeFormat.money(uiState.totalDebt), emphasized = true)
            if (uiState.pledgeInterest > 0L) HedgeLabelValue("其中質押未付利息", HedgeFormat.money(uiState.pledgeInterest))
            HedgeLabelValue("這個月要付", HedgeFormat.money(uiState.monthlyOutflow))
            HedgeHint("這個月要付 = 貸款月付金＋質押一個月約多少利息；「整體資產」分頁會用負債合計算淨值。")
        }
        HedgeSectionCard(title = "質押") {
            if (uiState.pledges.isEmpty()) HedgeHint("還沒有質押公司。先新增公司，再在下面新增質押。")
            uiState.pledges.forEachIndexed { index, group ->
                if (index > 0) HorizontalDivider()
                PledgeCompanySection(
                    group = group,
                    onModeChange = { viewModel.setRatioMode(group.company, it) },
                    onEditCompany = { companyDialogId = group.company.id },
                    onAddPledge = { addingPledgeTo = group.company.id },
                    onRowClick = { editingId = it.record.id }
                )
            }
            OutlinedButton(onClick = { companyDialogId = 0L }, modifier = Modifier.fillMaxWidth()) { Text("新增質押公司") }
            if (uiState.pledges.isNotEmpty()) {
                HedgeHint("質押利息每天算：借款 × 年利率 ÷ 365，借款日隔天看到第一天的利息，沒繳就累計進負債。維持率只看借款，不含利息。")
                HedgeHint("整合 = 全部質押股票市值 ÷ 全部借款；單筆 = 每一筆各自算。提醒和通知照選的算。")
            }
            HedgeHint(
                "維持率低於 ${uiState.thresholds.watchPercent}% 黃字「注意」，" +
                    "低於 ${uiState.thresholds.topUpPercent}% 紅字「要先補錢」；右上角齒輪可以改。"
            )
        }
        HedgeSectionCard(title = "貸款") {
            if (uiState.loans.isEmpty()) HedgeHint("還沒有貸款紀錄。按右下角新增，選「貸款」。")
            uiState.loans.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider()
                LoanItem(row = row, onClick = { editingId = row.record.id })
            }
        }
        HedgeHint(
            "點一筆可以修改或刪除。利率變了：點那筆，按「新增利率調整」，填生效日和新利率，之前的不會重算；貸款的月付金和預計繳完會跟著變。質押利息繳掉了、或和券商不一樣：點那筆質押，按「新增未付利息校正」。" +
                "剩餘本金和銀行不一樣：點那筆貸款，按「新增剩餘本金校正」，填銀行顯示的數字和日期，每一期都可以校正。" +
                "提前還款或只知道現在剩多少時：把本金改成現在的剩餘、撥款日改成最近一次繳款日、期數改成剩下的期數、年利率填現在的（舊的利率調整要先刪掉）。" +
                "改負債只會重算今天的整體資產，之前存的點不動。"
        )
        // 底部留白，最後一筆不被新增鈕擋住
        Box(Modifier.padding(32.dp))
    }

    if (editingThresholds) {
        PledgeAlertDialog(
            initial = uiState.thresholds,
            onDismiss = { onEditingThresholdsChange(false) },
            onConfirm = { watch, topUp, onResult ->
                viewModel.saveThresholds(watch, topUp) { error ->
                    onResult(error)
                    if (error == null) onEditingThresholdsChange(false)
                }
            }
        )
    }

    if (adding) {
        DebtDialog(
            title = "新增質押或貸款",
            initial = DebtForm.empty(DebtType.LOAN, viewModel.today()),
            today = viewModel.today(),
            companies = uiState.companies,
            typeEditable = true,
            isNew = true,
            onAddCompany = { form, onError, onSaved -> viewModel.saveCompany(0L, form, onError, onSaved) },
            onDismiss = { onAddingChange(false) },
            onConfirm = { form, onResult ->
                viewModel.save(0L, form) { error ->
                    onResult(error)
                    if (error == null) onAddingChange(false)
                }
            }
        )
    }

    uiState.companies.firstOrNull { it.id == addingPledgeTo }?.let { company ->
        DebtDialog(
            title = "新增質押",
            initial = DebtForm.emptyPledge(company, viewModel.today()),
            today = viewModel.today(),
            companies = uiState.companies,
            typeEditable = false,
            isNew = true,
            onAddCompany = { form, onError, onSaved -> viewModel.saveCompany(0L, form, onError, onSaved) },
            onDismiss = { addingPledgeTo = null },
            onConfirm = { form, onResult ->
                viewModel.save(0L, form) { error ->
                    onResult(error)
                    if (error == null) addingPledgeTo = null
                }
            }
        )
    }

    (uiState.pledges.flatMap { it.rows } + uiState.loans).firstOrNull { it.record.id == editingId }?.let { row ->
        DebtDialog(
            title = "修改${row.record.type.label}",
            initial = DebtForm.from(row.record),
            today = viewModel.today(),
            companies = uiState.companies,
            typeEditable = false,
            isNew = false,
            onAddCompany = { form, onError, onSaved -> viewModel.saveCompany(0L, form, onError, onSaved) },
            onDismiss = { editingId = null },
            onDelete = { confirmDelete = row },
            onConfirm = { form, onResult ->
                viewModel.save(row.record.id, form) { error ->
                    onResult(error)
                    if (error == null) editingId = null
                }
            }
        )
    }

    confirmDelete?.let { row ->
        HedgeConfirmDialog(
            title = "刪除${row.record.type.label}",
            message = if (row.record.isCollateralOnly) {
                "確定刪除「${row.record.name}」${row.record.pledgedSymbol.orEmpty()} ${HedgeFormat.money(row.record.pledgedShares ?: 0L)} 股的這筆擔保品？公司會留著。"
            } else if (row.record.type == DebtType.PLEDGE) {
                "確定刪除「${row.record.name}」借款 ${HedgeFormat.money(row.record.principal)} 的這筆質押？公司會留著，之前存的整體資產點不會改。"
            } else {
                "確定刪除「${row.record.name}」？之前存的整體資產點不會改。"
            },
            onConfirm = {
                viewModel.delete(row.record.id)
                confirmDelete = null
                editingId = null
            },
            onDismiss = { confirmDelete = null }
        )
    }

    companyDialogId?.let { id ->
        val company = uiState.companies.firstOrNull { it.id == id }
        PledgeCompanyDialog(
            title = if (company == null) "新增質押公司" else "修改質押公司",
            initial = company?.let { PledgeCompanyForm.from(it) } ?: PledgeCompanyForm(),
            onDismiss = { companyDialogId = null },
            onDelete = company?.let {
                { onResult ->
                    val count = uiState.pledges.firstOrNull { group -> group.company.id == id }?.rows.orEmpty().size
                    if (count > 0) {
                        onResult("這家還有 $count 筆質押，先把質押刪掉或改到別家，才能刪公司")
                    } else {
                        confirmDeleteCompany = it
                    }
                }
            },
            onConfirm = { form, onResult ->
                viewModel.saveCompany(id, form, onError = onResult, onSaved = { companyDialogId = null })
            }
        )
    }

    confirmDeleteCompany?.let { company ->
        HedgeConfirmDialog(
            title = "刪除質押公司",
            message = "確定刪除「${company.name}」？它的維持率算法和預設年利率會一起刪掉。",
            onConfirm = {
                viewModel.deleteCompany(company.id) { error -> if (error == null) companyDialogId = null }
                confirmDeleteCompany = null
            },
            onDismiss = { confirmDeleteCompany = null }
        )
    }
}

/** 一家質押公司（2026-12-23）：改公司、選維持率算法、整合維持率、列出每一筆、在這家新增質押 */
@Composable
private fun PledgeCompanySection(
    group: PledgeGroupRow,
    onModeChange: (PledgeRatioMode) -> Unit,
    onEditCompany: () -> Unit,
    onAddPledge: () -> Unit,
    onRowClick: (DebtRow) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(group.company.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            if (group.hasCompany) TextButton(onClick = onEditCompany) { Text("修改公司") }
        }
        group.company.defaultRatePpm?.let { HedgeLabelValue("預設年利率", ratePercent(it)) }
        if (group.hasMany) HedgeLabelValue("借款合計", HedgeFormat.money(group.totalLoan), emphasized = true)
        if (group.hasMany && group.totalInterest > 0L) HedgeLabelValue("未付利息合計", HedgeFormat.money(group.totalInterest))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "維持率算法",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            PledgeRatioMode.entries.forEach { option ->
                SelectChip(
                    selected = group.company.ratioMode == option,
                    onClick = { onModeChange(option) },
                    enabled = group.hasCompany,
                    label = { Text(option.label) }
                )
            }
        }
        group.modeHint()?.let { HedgeHint(it) }
        if (group.hasMany && group.usesCombined) {
            group.combined.percent?.let { percent ->
                MaintenanceValue("整合維持率（參考）", percent, group.combinedLevel)
                AlertLevelHint(group.combinedLevel)
            }
        }
        group.combinedHints().forEach { HedgeHint(it) }
        group.rows.forEachIndexed { index, row ->
            val title = if (group.hasMany) "第 ${index + 1} 筆" else null
            if (row.record.isCollateralOnly) {
                CollateralItem(
                    row = row,
                    title = title,
                    isSeparate = group.company.ratioMode == PledgeRatioMode.SEPARATE,
                    onClick = { onRowClick(row) }
                )
            } else {
                PledgeItem(row = row, title = title, showAlert = group.rowsShowAlert, onClick = { onRowClick(row) })
            }
        }
        if (group.hasCompany) {
            TextButton(onClick = onAddPledge, modifier = Modifier.fillMaxWidth()) { Text("＋ 在這家新增質押") }
        }
    }
}

/** 維持率數字；[level] 是 null 時不上色（提醒看別的地方） */
@Composable
private fun MaintenanceValue(label: String, percent: Double, level: PledgeAlertLevel?) {
    HedgeLabelValue(
        label = label,
        value = String.format(Locale.US, "%.1f%%", percent),
        valueColor = when (level) {
            PledgeAlertLevel.TOP_UP -> TopUpColor
            PledgeAlertLevel.WATCH -> WatchColor
            else -> Color.Unspecified
        }
    )
}

/** 不能只靠顏色：低於提醒線時多一行字 */
@Composable
private fun AlertLevelHint(level: PledgeAlertLevel?) {
    when (level) {
        PledgeAlertLevel.TOP_UP -> HedgeHint("低於補錢線：要先補錢或還一部分，免得到券商追繳線。", isError = true)
        PledgeAlertLevel.WATCH -> HedgeHint("低於注意線：留意股價，準備好補錢的錢。")
        else -> Unit
    }
}

/**
 * 一筆質押。
 * @param title 同一家有好幾筆時的「第幾筆」；只有一筆時 null（公司名稱已經寫在上面）
 * @param showAlert false 時維持率只給數字，不上色也不寫提醒（提醒看整合的）
 */
@Composable
private fun PledgeItem(row: DebtRow, title: String?, showAlert: Boolean, onClick: () -> Unit) {
    val record = row.record
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        title?.let { Text(it, style = MaterialTheme.typography.titleSmall) }
        HedgeLabelValue("借款", HedgeFormat.money(record.principal), emphasized = true)
        HedgeLabelValue("年利率", ratePercent(row.currentRatePpm))
        PledgeRateHints(row)
        HedgeLabelValue("每月利息約", HedgeFormat.money(row.monthly ?: 0L))
        PledgeInterest(row)
        HedgeLabelValue("借款日", record.startDate.toString())
        val symbol = record.pledgedSymbol
        val shares = record.pledgedShares
        if (symbol != null && shares != null) {
            HedgeLabelValue("質押股票", "$symbol ${HedgeFormat.money(shares)} 股")
            val percent = row.maintenancePercent
            if (percent == null) {
                HedgeHint("還沒有 $symbol 的報價，到首頁更新報價後就會算維持率。")
            } else {
                val level = row.alertLevel.takeIf { showAlert }
                MaintenanceValue(if (showAlert) "維持率（參考）" else "單筆維持率（參考）", percent, level)
                AlertLevelHint(level)
                row.price?.let { HedgeHint("用現價 ${HedgeFormat.spotPrice(it)} 算；追繳線以你的券商為準。") }
            }
        } else if (title != null) {
            HedgeHint("沒填質押股票，這筆算不出單筆維持率。")
        }
        if (row.notStarted) HedgeHint("借款日還沒到，今天先不算進負債。")
        if (record.note.isNotBlank()) HedgeHint(record.note)
    }
}

/** 質押的利率調整（2026-12-24）：已經生效的和還沒生效的 */
@Composable
private fun PledgeRateHints(row: DebtRow) {
    row.lastRateChange?.let {
        HedgeHint("${it.effectiveDate} 起調整（借款時 ${ratePercent(row.record.annualRatePpm)}）")
    }
    row.upcomingRateChange?.let { HedgeHint("${it.effectiveDate} 起會改成 ${ratePercent(it.annualRatePpm)}") }
}

/** 累計的未付利息（2026-12-24）；借款日還沒到時不顯示 */
@Composable
private fun PledgeInterest(row: DebtRow) {
    val pledge = row.pledge ?: return
    HedgeLabelValue("未付利息", HedgeFormat.money(pledge.accruedInterest))
    pledge.lastCorrection?.let {
        HedgeHint("從 ${it.date} 校正的 ${HedgeFormat.money(it.balance)} 接著每天累計")
    }
}

/**
 * 一筆只補擔保品、沒有借款的質押（2026-12-24）：只列股票和市值，沒有自己的維持率。
 * @param isSeparate 這家選「單筆」時，擔保品拉不高其他筆的維持率，多一行說明
 */
@Composable
private fun CollateralItem(row: DebtRow, title: String?, isSeparate: Boolean, onClick: () -> Unit) {
    val record = row.record
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(listOfNotNull(title, "只補擔保品").joinToString("・"), style = MaterialTheme.typography.titleSmall)
        HedgeLabelValue("質押股票", "${record.pledgedSymbol.orEmpty()} ${HedgeFormat.money(record.pledgedShares ?: 0L)} 股")
        val value = row.pledgedValue
        if (value == null) {
            HedgeHint("還沒有 ${record.pledgedSymbol.orEmpty()} 的報價，到首頁更新報價後就會算市值。")
        } else {
            HedgeLabelValue("股票市值", HedgeFormat.money(value))
        }
        HedgeLabelValue("質押日", record.startDate.toString())
        // 借款還清但利息還沒繳的，留著到校正成 0
        if ((row.pledge?.accruedInterest ?: 0L) > 0L) PledgeInterest(row)
        if (isSeparate) HedgeHint("這家選「單筆」，擔保品不會拉高其他筆的維持率；要一起算就改選「整合」。")
        if (row.notStarted) HedgeHint("質押日還沒到，今天先不算進維持率。")
        if (record.note.isNotBlank()) HedgeHint(record.note)
    }
}

@Composable
private fun LoanItem(row: DebtRow, onClick: () -> Unit) {
    val record = row.record
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(record.name, style = MaterialTheme.typography.titleSmall)
        HedgeLabelValue("剩餘本金", HedgeFormat.money(row.remaining), emphasized = true)
        row.lastCorrection?.let {
            HedgeHint("從 ${it.date} 校正的 ${HedgeFormat.money(it.balance)} 往下算")
        }
        HedgeLabelValue("原始本金", HedgeFormat.money(record.principal))
        HedgeLabelValue("年利率", ratePercent(row.currentRatePpm))
        if (record.interestMethod == InterestMethod.ACTUAL_DAYS) HedgeLabelValue("利息算法", record.interestMethod.label)
        row.lastRateChange?.let {
            HedgeHint("${it.effectiveDate} 起調整（撥款時 ${ratePercent(record.annualRatePpm)}）")
        }
        row.upcomingRateChange?.let {
            HedgeHint("${it.effectiveDate} 起會改成 ${ratePercent(it.annualRatePpm)}")
        }
        val monthly = row.monthly
        HedgeLabelValue(
            "月付金",
            when {
                monthly == null -> "沒有設定"
                row.monthlyIsComputed -> "${HedgeFormat.money(monthly)}（用期數算）"
                else -> HedgeFormat.money(monthly)
            }
        )
        val term = record.termMonths
        HedgeLabelValue("已繳", if (term != null) "${row.paymentsMade} / $term 期" else "${row.paymentsMade} 期")
        row.payoffDate?.let { HedgeLabelValue("預計繳完", it.toString()) }
        HedgeLabelValue("撥款日", record.startDate.toString())
        when {
            row.notStarted -> HedgeHint("撥款日還沒到，今天先不算進負債。")
            row.remaining == 0L -> HedgeHint("已經繳完了。不想再看到可以刪除，之前存的整體資產點不會改。")
            monthly == null -> HedgeHint("沒有期數也沒有月付金，剩餘一直算原始本金。")
        }
        if (record.note.isNotBlank()) HedgeHint(record.note)
    }
}
