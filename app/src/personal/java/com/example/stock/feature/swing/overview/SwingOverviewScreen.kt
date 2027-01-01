package com.example.stock.feature.swing.overview

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.swing.model.SwingDebtRepayment
import com.example.stock.core.domain.swing.model.SwingDebtStatus
import com.example.stock.core.domain.swing.model.SwingOverview
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingQuarterPreview
import com.example.stock.core.domain.swing.model.SwingSettlement
import com.example.stock.core.domain.swing.model.SwingSettlementRow
import com.example.stock.core.ui.component.SelectChip
import com.example.stock.feature.swing.common.SwingConfirmDialog
import com.example.stock.feature.swing.common.SwingFormat
import com.example.stock.feature.swing.common.SwingHint
import com.example.stock.feature.swing.common.SwingLabelValue
import com.example.stock.feature.swing.common.SwingRoutes
import com.example.stock.feature.swing.common.SwingScaffold
import com.example.stock.feature.swing.common.SwingSectionCard

/**
 * 波段帳戶季結算總覽頁（卡 41）：進行中這一季的即時試算、到期待結算的季、歷史各季。
 * 每個波段帳戶各自一條（2026-12-30）：有其他帳戶的紀錄時上面可以切過去看，只有目前的波段帳戶能結算和修改。
 * 只有最後一季能修改、刪除。
 */
@Composable
fun SwingOverviewScreen(
    onNavigate: (String) -> Unit,
    viewModel: SwingOverviewViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var deleting by remember { mutableStateOf<SwingSettlement?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var repaying by rememberSaveable { mutableStateOf(false) }
    var deletingRepayment by remember { mutableStateOf<SwingDebtRepayment?>(null) }

    SwingScaffold(
        title = "波段季結算",
        // 波段是底部分頁的第一頁，不顯示返回箭頭（2026-12-17）
        onBack = null,
        actions = {
            IconButton(onClick = { onNavigate(SwingRoutes.SETTINGS) }) {
                Icon(Icons.Default.Settings, contentDescription = "季結算設定")
            }
        }
    ) { padding ->
        val overview = uiState.overview
        if (overview == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@SwingScaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            error?.let { message -> item { SwingHint(message, isError = true) } }
            item { AccountSection(overview, onNavigate) }
            if (overview.tabs.size > 1) {
                item { AccountTabs(overview, onSelect = viewModel::viewAccount) }
            }
            overview.legacy?.let { legacy ->
                item { SwingLegacyOwnerCard(legacy, onConfirm = { id -> viewModel.assignLegacy(id) { error = it } }) }
            }
            if (overview.hasNoSettlement) {
                item { NewAccountHint(overview) }
            }
            if (overview.needsFirstSettlement) {
                uiState.firstQuarter?.let { first ->
                    item {
                        FirstSettlementSection(
                            quarter = first,
                            onPrevious = viewModel::previousFirstQuarter,
                            onNext = viewModel::nextFirstQuarter,
                            onStart = { onNavigate(SwingRoutes.settle(first)) }
                        )
                    }
                }
            }
            if (overview.dueQuarters.isNotEmpty()) {
                item { DueSection(overview.dueQuarters, onNavigate) }
            }
            overview.currentPreview?.let { preview -> item { PreviewSection(preview) } }
            overview.debtStatus?.takeIf { it.remainingDebt != 0L || it.pendingRepayments.isNotEmpty() }?.let { status ->
                item {
                    DebtSection(status, onRepay = { repaying = true }, onDelete = { deletingRepayment = it })
                }
            }
            items(overview.history.asReversed(), key = { "${it.settlement.accountId}/${it.settlement.quarter}" }) { row ->
                HistoryItem(
                    row = row,
                    canEdit = row.isLast && overview.isViewingSelected,
                    onEdit = { onNavigate(SwingRoutes.edit(row.settlement.quarter)) },
                    onDelete = { deleting = row.settlement }
                )
            }
        }
    }

    deleting?.let { settlement ->
        SwingConfirmDialog(
            title = "刪除 ${settlement.quarter} 的結算？",
            message = "會一併刪除這一季在核心記錄的分紅提領出金。刪除後可以重新結算。",
            onConfirm = {
                deleting = null
                viewModel.deleteLast(settlement.accountId, settlement.quarter) { error = it }
            },
            onDismiss = { deleting = null }
        )
    }

    val debtStatus = uiState.overview?.debtStatus
    if (repaying && debtStatus != null) {
        SwingDebtRepaymentDialog(
            status = debtStatus,
            initialDate = viewModel.today(),
            onRecordNew = { date, amount, onResult -> viewModel.recordRepayment(date, amount, "", onResult) },
            onLinkExisting = { id, onResult -> viewModel.linkRepayment(id, "", onResult) },
            onDismiss = { repaying = false }
        )
    }

    deletingRepayment?.let { repayment ->
        SwingConfirmDialog(
            title = "刪除這筆償還？",
            message = if (repayment.createdCoreWithdrawal) "會一併刪除核心裡那筆出金。" else "核心裡那筆出金會留著，之後算回當季新投入資金。",
            onConfirm = {
                deletingRepayment = null
                viewModel.deleteRepayment(repayment.id) { error = it }
            },
            onDismiss = { deletingRepayment = null }
        )
    }
}

@Composable
private fun DebtSection(status: SwingDebtStatus, onRepay: () -> Unit, onDelete: (SwingDebtRepayment) -> Unit) {
    SwingSectionCard(title = "償還欠帳") {
        SwingLabelValue("${status.lastQuarter} 剩餘欠帳 N", SwingFormat.money(status.remainingDebt))
        status.pendingRepayments.forEach { repayment ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                SwingLabelValue("${repayment.date} 償還", "−${SwingFormat.money(repayment.amount)}", modifier = Modifier.weight(1f))
                TextButton(onClick = { onDelete(repayment) }) { Text("刪除", color = MaterialTheme.colorScheme.error) }
            }
        }
        SwingLabelValue("目前欠帳", SwingFormat.money(status.outstandingDebt), emphasized = true)
        if (status.outstandingDebt < 0L) SwingHint("多還了 ${SwingFormat.money(-status.outstandingDebt)}，之後的分紅會先扣回來。")
        status.settledRepayments.take(3).forEach { repayment ->
            SwingHint("${repayment.date} 償還 ${SwingFormat.money(repayment.amount)}（已算進結算）")
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            OutlinedButton(onClick = onRepay) { Text("記一筆償還") }
        }
    }
}

@Composable
private fun AccountSection(overview: SwingOverview, onNavigate: (String) -> Unit) {
    val account = overview.account
    if (account == null) {
        SwingSectionCard(title = "波段帳戶") {
            SwingHint("還沒選擇波段帳戶。請到設定選擇一個新台幣、有開現金管理的帳戶。")
            Button(onClick = { onNavigate(SwingRoutes.SETTINGS) }) { Text("前往設定") }
        }
    } else {
        SwingHint(
            "波段帳戶：${account.name}　分紅 ${SwingFormat.percent(overview.settings.profitShareBp)}、" +
                "現金提領上限 ${SwingFormat.percent(overview.settings.cashCapBp)}"
        )
    }
}

/** 看哪個帳戶的結算；只有一個帳戶時不顯示 */
@Composable
private fun AccountTabs(overview: SwingOverview, onSelect: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            overview.tabs.forEach { tab ->
                SelectChip(
                    selected = tab.id == overview.viewedAccountId,
                    onClick = { onSelect(tab.id) },
                    label = { Text(tab.name) }
                )
            }
        }
        if (!overview.isViewingSelected && overview.legacy == null) {
            SwingHint("這是以前波段帳戶的紀錄，只能看。要接著結算或修改，到設定把波段帳戶換回來。")
        }
    }
}

/** 目前的波段帳戶還沒有結算過：說明第一季從哪裡開始 */
@Composable
private fun NewAccountHint(overview: SwingOverview) {
    val start = overview.startQuarter
    SwingHint(
        when {
            start == null -> "這個帳戶還沒有任何交易。先記一筆入金，就會從那一季開始算。"
            overview.currentPreview != null -> "這個帳戶從 $start 開始，季末結束後會詢問結算，不用補登。"
            overview.dueQuarters.isNotEmpty() -> "這個帳戶從 $start 開始，第一次結算就是這一季，不會接到別的帳戶的金額。"
            else -> "這個帳戶從 $start 就有交易，還沒有結算紀錄。"
        }
    )
}

@Composable
private fun FirstSettlementSection(quarter: SwingQuarter, onPrevious: () -> Unit, onNext: () -> Unit, onStart: () -> Unit) {
    SwingSectionCard(title = "補登第一季") {
        SwingHint("選從哪一季開始結算，季初實質起點會先帶入那時的資產，可以改。之後每季到期時會自動詢問。")
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onPrevious) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "前一季") }
            Text(quarter.toString(), style = MaterialTheme.typography.titleMedium)
            IconButton(onClick = onNext) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "後一季") }
            Box(Modifier.weight(1f))
            Button(onClick = onStart) { Text("補登") }
        }
    }
}

@Composable
private fun DueSection(dueQuarters: List<SwingQuarter>, onNavigate: (String) -> Unit) {
    val first = dueQuarters.first()
    SwingSectionCard(title = "待結算") {
        SwingHint(
            if (dueQuarters.size == 1) "$first 已經結束，還沒結算。"
            else "有 ${dueQuarters.size} 季還沒結算（${dueQuarters.joinToString("、")}），從最早的一季開始。"
        )
        Button(onClick = { onNavigate(SwingRoutes.settle(first)) }) { Text("結算 $first") }
    }
}

@Composable
private fun PreviewSection(preview: SwingQuarterPreview) {
    val input = preview.input
    val result = preview.result
    SwingSectionCard(title = "${preview.quarter} 即時試算（${preview.values.date}）") {
        SwingLabelValue("季初實質起點 B", SwingFormat.money(input.startBase))
        SwingLabelValue("當季新投入資金 C", SwingFormat.signedMoney(input.newCapital))
        if (preview.movedStocks != 0L) SwingHint("C 含換帳戶的股票，照移動當天市值預扣賣出手續費和稅 ${SwingFormat.signedMoney(preview.movedStocks)}")
        SwingLabelValue("成本防線 D", SwingFormat.money(result.costLine))
        SwingLabelValue("目前現金 F", SwingFormat.money(input.endCash))
        SwingLabelValue("目前庫存價值 G（已預扣）", SwingFormat.money(input.endHoldings))
        SwingHint(SwingFormat.sellCost(preview.values))
        SwingLabelValue("結算基底 H", SwingFormat.money(result.settlementBase))
        SwingLabelValue("溢出淨利潤 I", SwingFormat.money(result.excessProfit))
        SwingLabelValue("前季欠帳 E", SwingFormat.money(input.carriedDebt))
        SwingLabelValue("應分配分紅 J", SwingFormat.money(result.entitledDividend))
        SwingLabelValue("目前可提領 K", SwingFormat.money(result.withdrawable), emphasized = true)
        SwingHint("用目前的現金與市值試算，季末結算時改用季末那天的快照和收盤價。")
    }
}

@Composable
private fun HistoryItem(row: SwingSettlementRow, canEdit: Boolean, onEdit: () -> Unit, onDelete: () -> Unit) {
    val settlement = row.settlement
    val input = settlement.input
    val result = row.result
    SwingSectionCard(title = "${settlement.quarter}（${settlement.settledDate} 結算）") {
        SwingLabelValue("季初實質起點 B", SwingFormat.money(input.startBase))
        SwingLabelValue("當季新投入資金 C", SwingFormat.signedMoney(input.newCapital))
        SwingLabelValue("成本防線 D", SwingFormat.money(result.costLine))
        SwingLabelValue("季末現金 F／庫存 G", "${SwingFormat.money(input.endCash)}／${SwingFormat.money(input.endHoldings)}")
        SwingLabelValue("結算基底 H", SwingFormat.money(result.settlementBase))
        SwingLabelValue("溢出淨利潤 I", SwingFormat.money(result.excessProfit))
        SwingLabelValue("應分配分紅 J（含前季欠帳 ${SwingFormat.money(input.carriedDebt)}）", SwingFormat.money(result.entitledDividend))
        SwingLabelValue("可提領 K", SwingFormat.money(result.withdrawable))
        SwingLabelValue("實際提領 M", SwingFormat.money(input.withdrawn), emphasized = true)
        SwingLabelValue("季末留存 L", SwingFormat.money(result.retained))
        SwingLabelValue("剩餘欠帳 N", SwingFormat.money(result.remainingDebt))
        row.benchmarkReturnBp?.let { SwingLabelValue("0050 當季報酬", SwingFormat.signedPercent(it)) }
        if (settlement.allocations.isNotEmpty() && input.withdrawn > 0L) {
            HorizontalDivider()
            settlement.allocations.forEach { line ->
                SwingLabelValue("${line.name}（${SwingFormat.percent(line.ratioBp)}）", SwingFormat.money(line.amount))
            }
            val remainder = input.withdrawn - settlement.allocations.sumOf { it.amount }
            if (remainder != 0L) SwingHint("取整後剩餘 ${SwingFormat.money(remainder)}")
        }
        row.withdrawalWarning?.let { SwingHint("⚠ ${it.message}：可以修改這一季的實際提領，或刪除後重新結算。", isError = true) }
        if (canEdit) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDelete) { Text("刪除", color = MaterialTheme.colorScheme.error) }
                OutlinedButton(onClick = onEdit) { Text("修改") }
            }
        }
    }
}
