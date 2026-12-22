package com.example.stock.feature.hedge.debt

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
    var editing by remember { mutableStateOf<DebtRow?>(null) }
    var confirmDelete by remember { mutableStateOf<DebtRow?>(null) }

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
            HedgeLabelValue("這個月要付", HedgeFormat.money(uiState.monthlyOutflow))
            HedgeHint("這個月要付 = 貸款月付金＋質押利息；「整體資產」分頁會用負債合計算淨值。")
        }
        HedgeSectionCard(title = "質押") {
            if (uiState.pledges.isEmpty()) HedgeHint("還沒有質押紀錄。按右下角新增，選「質押」。")
            uiState.pledges.forEachIndexed { index, row ->
                if (index > 0) HorizontalDivider()
                PledgeItem(row = row, onClick = { editing = row })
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
                LoanItem(row = row, onClick = { editing = row })
            }
        }
        HedgeHint(
            "點一筆可以修改或刪除。利率變了：點那筆貸款，按「新增利率調整」，填生效日和新利率，月付金和預計繳完會跟著重算。" +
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
            typeEditable = true,
            onDismiss = { onAddingChange(false) },
            onConfirm = { form, onResult ->
                viewModel.save(0L, form) { error ->
                    onResult(error)
                    if (error == null) onAddingChange(false)
                }
            }
        )
    }

    editing?.let { row ->
        DebtDialog(
            title = "修改${row.record.type.label}",
            initial = DebtForm.from(row.record),
            today = viewModel.today(),
            typeEditable = false,
            onDismiss = { editing = null },
            onDelete = { confirmDelete = row },
            onConfirm = { form, onResult ->
                viewModel.save(row.record.id, form) { error ->
                    onResult(error)
                    if (error == null) editing = null
                }
            }
        )
    }

    confirmDelete?.let { row ->
        HedgeConfirmDialog(
            title = "刪除${row.record.type.label}",
            message = "確定刪除「${row.record.name}」？之前存的整體資產點不會改。",
            onConfirm = {
                viewModel.delete(row.record.id)
                confirmDelete = null
                editing = null
            },
            onDismiss = { confirmDelete = null }
        )
    }
}

@Composable
private fun PledgeItem(row: DebtRow, onClick: () -> Unit) {
    val record = row.record
    Column(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(record.name, style = MaterialTheme.typography.titleSmall)
        HedgeLabelValue("借款", HedgeFormat.money(record.principal), emphasized = true)
        HedgeLabelValue("年利率", ratePercent(record.annualRatePpm))
        HedgeLabelValue("每月利息約", HedgeFormat.money(row.monthly ?: 0L))
        HedgeLabelValue("借款日", record.startDate.toString())
        val symbol = record.pledgedSymbol
        val shares = record.pledgedShares
        if (symbol != null && shares != null) {
            HedgeLabelValue("質押股票", "$symbol ${HedgeFormat.money(shares)} 股")
            val percent = row.maintenancePercent
            if (percent == null) {
                HedgeHint("還沒有 $symbol 的報價，到首頁更新報價後就會算維持率。")
            } else {
                HedgeLabelValue(
                    label = "維持率（參考）",
                    value = String.format(Locale.US, "%.1f%%", percent),
                    valueColor = when (row.alertLevel) {
                        PledgeAlertLevel.TOP_UP -> TopUpColor
                        PledgeAlertLevel.WATCH -> WatchColor
                        else -> Color.Unspecified
                    }
                )
                // 不能只靠顏色：低於提醒線時多一行字
                when (row.alertLevel) {
                    PledgeAlertLevel.TOP_UP -> HedgeHint("低於補錢線：要先補錢或還一部分，免得到券商追繳線。", isError = true)
                    PledgeAlertLevel.WATCH -> HedgeHint("低於注意線：留意股價，準備好補錢的錢。")
                    else -> Unit
                }
                row.price?.let { HedgeHint("用現價 ${HedgeFormat.spotPrice(it)} 算；追繳線以你的券商為準。") }
            }
        }
        if (row.notStarted) HedgeHint("借款日還沒到，今天先不算進負債。")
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
