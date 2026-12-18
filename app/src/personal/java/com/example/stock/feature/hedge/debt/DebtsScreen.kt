package com.example.stock.feature.hedge.debt

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import com.example.stock.feature.hedge.common.HedgeConfirmDialog
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeScaffold
import com.example.stock.feature.hedge.common.HedgeSectionCard
import java.util.Locale

/** 維持率低於這個數字時標紅（一般券商的追繳線，實際以券商為準） */
private const val PLEDGE_WARNING_PERCENT = 130.0
private val WarningColor = Color(0xFFE53935)

/**
 * 質押和貸款頁（2026-12-18，只有 Pro）：記負債，整體資產頁會扣掉它們算淨值。
 * 入口在避險頁期貨分頁的清單、和整體資產頁的「管理質押和貸款」。
 */
@Composable
fun DebtsScreen(
    onBack: () -> Unit,
    viewModel: DebtsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<DebtRow?>(null) }
    var confirmDelete by remember { mutableStateOf<DebtRow?>(null) }

    HedgeScaffold(
        title = "質押和貸款",
        onBack = onBack,
        floatingActionButton = {
            FloatingActionButton(onClick = { adding = true }) {
                Icon(Icons.Default.Add, contentDescription = "新增質押或貸款")
            }
        }
    ) { padding ->
        if (!uiState.isLoaded) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@HedgeScaffold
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
                HedgeHint("這個月要付 = 貸款月付金＋質押利息；整體資產頁會用負債合計算淨值。")
            }
            HedgeSectionCard(title = "質押") {
                if (uiState.pledges.isEmpty()) HedgeHint("還沒有質押紀錄。按右下角新增，選「質押」。")
                uiState.pledges.forEachIndexed { index, row ->
                    if (index > 0) HorizontalDivider()
                    PledgeItem(row = row, onClick = { editing = row })
                }
            }
            HedgeSectionCard(title = "貸款") {
                if (uiState.loans.isEmpty()) HedgeHint("還沒有貸款紀錄。按右下角新增，選「貸款」。")
                uiState.loans.forEachIndexed { index, row ->
                    if (index > 0) HorizontalDivider()
                    LoanItem(row = row, onClick = { editing = row })
                }
            }
            HedgeHint(
                "點一筆可以修改或刪除。提前還款或只知道現在剩多少時：把本金改成現在的剩餘、撥款日改成最近一次繳款日、期數改成剩下的期數。" +
                    "改負債只會重算今天的整體資產，之前存的點不動。"
            )
            // 底部留白，最後一筆不被新增鈕擋住
            Box(Modifier.padding(32.dp))
        }
    }

    if (adding) {
        DebtDialog(
            title = "新增質押或貸款",
            initial = DebtForm.empty(DebtType.LOAN, viewModel.today()),
            today = viewModel.today(),
            typeEditable = true,
            onDismiss = { adding = false },
            onConfirm = { form, onResult ->
                viewModel.save(0L, form) { error ->
                    onResult(error)
                    if (error == null) adding = false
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
        HedgeLabelValue("年利率", HedgeFormat.bp(record.annualRateBp))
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
                    valueColor = if (percent < PLEDGE_WARNING_PERCENT) WarningColor else Color.Unspecified
                )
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
        HedgeLabelValue("原始本金", HedgeFormat.money(record.principal))
        HedgeLabelValue("年利率", HedgeFormat.bp(record.annualRateBp))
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
