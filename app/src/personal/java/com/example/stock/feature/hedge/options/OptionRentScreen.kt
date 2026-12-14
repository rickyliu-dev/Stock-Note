package com.example.stock.feature.hedge.options

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.hedge.calc.OptionRiskBudgetCalculator
import com.example.stock.core.domain.hedge.calc.OptionSpreadCalculator
import com.example.stock.core.domain.hedge.calc.OptionTakeProfitCalculator
import com.example.stock.core.domain.hedge.calc.Times100Parser
import com.example.stock.core.domain.hedge.model.OptionBudgetStatus
import com.example.stock.core.domain.hedge.model.OptionIncomeAllocation
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionRiskBudget
import com.example.stock.core.domain.hedge.model.OptionSideBudget
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import com.example.stock.feature.hedge.common.HedgeConfirmDialog
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeNumberField
import com.example.stock.feature.hedge.common.HedgeScaffold
import com.example.stock.feature.hedge.common.HedgeSectionCard

/**
 * 選擇權收租頁（卡 57，架構第十五節）：風險預算、收租組數試算、取利與資金分配（預留金、留存、可花、買回現貨、捐款）、未平倉與已平倉清單。
 * 損益在避險那個期貨帳戶裡；價差虧損和空單虧損一樣，由維持率補回與檢查點賣現貨先補期貨處理，這頁只記錄。
 * 不抓選擇權報價；預算不夠一組時只提醒，不擋新增（2026-12-14，小量試做）。
 */
@Composable
fun OptionRentScreen(
    onBack: () -> Unit,
    viewModel: OptionRentViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<OptionSpread?>(null) }
    var closing by remember { mutableStateOf<OptionSpread?>(null) }
    var confirmDeleteSpread by remember { mutableStateOf<OptionSpread?>(null) }
    var showConfig by remember { mutableStateOf(false) }
    var transferKind by remember { mutableStateOf<OptionIncomeTransferKind?>(null) }
    var confirmDeleteTransfer by remember { mutableStateOf<OptionIncomeTransfer?>(null) }
    var takingProfit by remember { mutableStateOf<OptionSpreadRow?>(null) }

    HedgeScaffold(
        title = "選擇權收租",
        onBack = onBack,
        actions = {
            IconButton(onClick = { showConfig = true }) {
                Icon(Icons.Default.Settings, contentDescription = "收租參數")
            }
        },
        floatingActionButton = {
            FloatingActionButton(onClick = { adding = true }) {
                Icon(Icons.Default.Add, contentDescription = "新增收租價差")
            }
        }
    ) { padding ->
        val overview = uiState.overview
        if (overview == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@HedgeScaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { BudgetSection(overview.budget) }
            item { TrialSection(overview.budget, overview.config) }
            item {
                AllocationSection(
                    allocation = overview.allocation,
                    cumulativeNetRent = overview.cumulativeNetRent,
                    transfers = overview.transfers,
                    missingCoreTransferIds = overview.missingCoreTransferIds,
                    onRecord = { transferKind = it },
                    onDeleteTransfer = { confirmDeleteTransfer = it }
                )
            }
            item { Text("未平倉", style = MaterialTheme.typography.titleMedium) }
            if (overview.openRows.isEmpty()) {
                item { HedgeHint("沒有未平倉的價差。按右下角新增。") }
            }
            items(overview.openRows, key = { "open-${it.spread.id}" }) { row ->
                SpreadRowItem(
                    row = row,
                    onClick = { editing = row.spread },
                    onClose = { closing = row.spread },
                    onTakeProfit = { takingProfit = row }
                )
                HorizontalDivider()
            }
            item { Text("已平倉", style = MaterialTheme.typography.titleMedium) }
            if (overview.closedRows.isEmpty()) {
                item { HedgeHint("還沒有已平倉的價差。") }
            }
            items(overview.closedRows, key = { "closed-${it.spread.id}" }) { row ->
                SpreadRowItem(row = row, onClick = { editing = row.spread }, onClose = null, onTakeProfit = { takingProfit = row })
                HorizontalDivider()
            }
            // 底部留白，最後一筆不被新增鈕擋住
            item { Box(Modifier.padding(40.dp)) }
        }
    }

    val overview = uiState.overview
    val pointValue = overview?.config?.pointValue ?: OptionRentConfig.DEFAULT.pointValue

    if (adding) {
        OptionSpreadDialog(
            initial = null,
            today = viewModel.today(),
            startClosed = false,
            pointValue = pointValue,
            onDismiss = { adding = false },
            onConfirm = { input, onResult ->
                viewModel.save(input) { error ->
                    onResult(error)
                    if (error == null) adding = false
                }
            }
        )
    }

    // 修改和平倉用同一個對話框；平倉時直接勾「已平倉」
    val target = closing ?: editing
    if (target != null) {
        val isClosing = closing != null
        val dismiss = {
            closing = null
            editing = null
        }
        OptionSpreadDialog(
            initial = target,
            today = viewModel.today(),
            startClosed = isClosing,
            pointValue = pointValue,
            onDismiss = dismiss,
            onDelete = if (isClosing) null else ({ confirmDeleteSpread = target }),
            onConfirm = { input, onResult ->
                viewModel.save(input) { error ->
                    onResult(error)
                    if (error == null) dismiss()
                }
            }
        )
    }

    confirmDeleteSpread?.let { spread ->
        HedgeConfirmDialog(
            title = "刪除這筆價差？",
            message = "${spread.openDate} ${spread.type.label} ${spread.sellStrike}／${spread.buyStrike} × ${spread.sets} 組。",
            onConfirm = {
                viewModel.deleteSpread(spread.id)
                confirmDeleteSpread = null
                editing = null
            },
            onDismiss = { confirmDeleteSpread = null }
        )
    }

    if (showConfig && overview != null) {
        OptionRentConfigDialog(
            config = overview.config,
            onDismiss = { showConfig = false },
            onReset = {
                viewModel.resetConfig()
                showConfig = false
            },
            onConfirm = { form, onResult ->
                viewModel.saveConfig(form) { error ->
                    onResult(error)
                    if (error == null) showConfig = false
                }
            }
        )
    }

    if (transferKind == OptionIncomeTransferKind.BUY_BACK) {
        OptionBuyBackDialog(
            today = viewModel.today(),
            candidates = uiState.buyBackCandidates,
            accountNames = uiState.accountNames,
            owed = overview?.allocation?.buyBackOwed,
            estimateFee = viewModel::estimateBuyBackFee,
            onDismiss = { transferKind = null },
            onConfirm = { date, candidate, priceText, sharesText, feeText, note, onResult ->
                viewModel.recordBuyBack(date, candidate, priceText, sharesText, feeText, note) { error ->
                    onResult(error)
                    if (error == null) transferKind = null
                }
            }
        )
    }

    transferKind?.takeIf { it != OptionIncomeTransferKind.BUY_BACK }?.let { kind ->
        val allocation = overview?.allocation
        val owed = when (kind) {
            OptionIncomeTransferKind.SPEND -> allocation?.spendOwed
            OptionIncomeTransferKind.BUY_BACK -> allocation?.buyBackOwed
            OptionIncomeTransferKind.DONATE -> allocation?.donation?.remaining
        }
        OptionIncomeTransferDialog(
            today = viewModel.today(),
            initialKind = kind,
            initialAmount = owed,
            onDismiss = { transferKind = null },
            onConfirm = { date, selectedKind, amountText, note, onResult ->
                viewModel.recordTransfer(date, selectedKind, amountText, note) { error ->
                    onResult(error)
                    if (error == null) transferKind = null
                }
            }
        )
    }

    val profitRow = takingProfit
    if (profitRow != null && overview != null) {
        OptionTakeProfitDialog(
            row = profitRow,
            config = overview.config,
            today = viewModel.today(),
            onDismiss = { takingProfit = null },
            onClear = { onResult ->
                viewModel.clearTakeProfit(profitRow.spread) { error ->
                    onResult(error)
                    if (error == null) takingProfit = null
                }
            },
            onConfirm = { date, amountText, onResult ->
                viewModel.recordTakeProfit(profitRow.spread, date, amountText) { error ->
                    onResult(error)
                    if (error == null) takingProfit = null
                }
            }
        )
    }

    confirmDeleteTransfer?.let { transfer ->
        HedgeConfirmDialog(
            title = "刪除這筆${transfer.kind.label}？",
            message = "${transfer.date} ${transfer.kind.label} ${HedgeFormat.money(transfer.amount)}。" +
                if (transfer.coreTransactionId != null) "現貨帳戶裡那筆買進也會一起刪掉。" else "",
            onConfirm = {
                viewModel.deleteTransfer(transfer.id)
                confirmDeleteTransfer = null
            },
            onDismiss = { confirmDeleteTransfer = null }
        )
    }
}

/** 風險預算（追蹤表「收租部位紀錄」第 5 列）：Call 用長方名目、Put 用淨空單名目，分開算 */
@Composable
private fun BudgetSection(budget: OptionRiskBudget) {
    HedgeSectionCard(title = "風險預算") {
        SideBudget(budget.call, notionalLabel = "長方名目")
        HedgeHint("長方名目 = 避險基礎 ＋ 未平倉期貨多單名目，和週檢視頁同一份計算。")
        HorizontalDivider()
        SideBudget(budget.put, notionalLabel = "淨空單名目")
        HedgeHint("Put 靠避險空單的獲利補，淨空單名目和週檢視頁同一份計算。空單不夠時預算是 0，只提醒，照樣可以新增。")
    }
}

@Composable
private fun SideBudget(side: OptionSideBudget, notionalLabel: String) {
    Text(side.type.label, style = MaterialTheme.typography.titleSmall)
    HedgeLabelValue(notionalLabel, HedgeFormat.money(side.notional))
    HedgeLabelValue("風險預算", HedgeFormat.money(side.budget), emphasized = true)
    HedgeLabelValue("未平倉最大虧損", HedgeFormat.money(side.openMaxLoss))
    HedgeLabelValue("使用率", side.usage?.let { HedgeFormat.percent(it) } ?: "—")
    HedgeLabelValue(
        "狀態",
        side.status.label,
        valueColor = if (side.status == OptionBudgetStatus.OVER) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    )
    if (side.remaining >= 0L) {
        HedgeLabelValue("剩下的預算", HedgeFormat.money(side.remaining))
    } else {
        HedgeLabelValue("超出預算", HedgeFormat.money(-side.remaining), valueColor = MaterialTheme.colorScheme.error)
    }
}

/** 收租組數試算：選 Call 或 Put，輸入寬度與收到點數，算每組最大虧損與那一邊還能開幾組 */
@Composable
private fun TrialSection(budget: OptionRiskBudget, config: OptionRentConfig) {
    var type by remember { mutableStateOf(OptionSpreadType.CALL) }
    var widthText by remember { mutableStateOf("") }
    var premiumText by remember { mutableStateOf("") }
    HedgeSectionCard(title = "收租組數試算") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionSpreadType.entries.forEach { option ->
                FilterChip(
                    selected = type == option,
                    onClick = { type = option },
                    label = { Text(option.label) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HedgeNumberField(
                value = widthText,
                onValueChange = { widthText = it },
                label = "寬度（點）",
                modifier = Modifier.weight(1f)
            )
            HedgeNumberField(
                value = premiumText,
                onValueChange = { premiumText = it },
                label = "收到點數",
                decimal = true,
                modifier = Modifier.weight(1f)
            )
        }
        val width = widthText.replace(",", "").trim().toLongOrNull()?.takeIf { it > 0L }
        val premium = Times100Parser.parse(premiumText)
        if (width == null || premium == null) {
            HedgeHint("例如寬度 50 點、收到 12 點。")
            return@HedgeSectionCard
        }
        val remaining = budget.of(type).remaining
        val perSet = OptionSpreadCalculator.figures(width, premium, 1L, config.pointValue)
        val sets = OptionRiskBudgetCalculator.setsAvailable(remaining, perSet.maxLoss)
        HedgeLabelValue("每組最大虧損", HedgeFormat.money(perSet.maxLoss))
        HedgeLabelValue("每組最大獲利", HedgeFormat.money(perSet.maxProfit))
        HedgeLabelValue(
            "突破時建議取利（每組）",
            HedgeFormat.money(OptionTakeProfitCalculator.suggested(perSet.maxLoss, config.takeProfitMultipleTimes100))
        )
        when {
            sets == null -> HedgeHint("收到點數要小於寬度才算得出來。", isError = true)
            sets > 0L -> HedgeLabelValue("${type.label} 還能開", "$sets 組", emphasized = true)
            else -> {
                HedgeLabelValue("${type.label} 還能開", "0 組", emphasized = true)
                // 小量試做：只提醒，不擋新增
                HedgeHint(
                    "預算不夠一組：開 1 組會超出 ${type.label} 預算 ${HedgeFormat.money(perSet.maxLoss - remaining)}。只是提醒，照樣可以新增紀錄。",
                    isError = true
                )
            }
        }
    }
}

/**
 * 資金分配（2026-12-14 決定）：兩筆錢各用一組固定比例。
 * 取利扣掉預留金後分可花與買回；結算回收（退回的預留金 ＋ 結算損益）分留存、買回、可花。捐款從可花出。
 */
@Composable
private fun AllocationSection(
    allocation: OptionIncomeAllocation,
    cumulativeNetRent: Long,
    transfers: List<OptionIncomeTransfer>,
    missingCoreTransferIds: Set<Long>,
    onRecord: (OptionIncomeTransferKind) -> Unit,
    onDeleteTransfer: (OptionIncomeTransfer) -> Unit
) {
    val error = MaterialTheme.colorScheme.error
    HedgeSectionCard(title = "資金分配") {
        Text("取利（突破後賣現貨）", style = MaterialTheme.typography.titleSmall)
        HedgeLabelValue("取利實收合計", HedgeFormat.money(allocation.takeProfitTotal))
        HedgeLabelValue("預留金（未平倉）", HedgeFormat.money(allocation.reserved))
        HedgeLabelValue("取利可用", HedgeFormat.money(allocation.takeProfitAvailable), emphasized = true)
        HedgeLabelValue("　可花／買回", "${HedgeFormat.money(allocation.takeProfitSpend)}／${HedgeFormat.money(allocation.takeProfitBuyBack)}")
        HedgeHint("取利先扣這組最大虧損當預留金，剩下的照比例分。")
        HorizontalDivider()
        Text("結算回收（平倉後）", style = MaterialTheme.typography.titleSmall)
        HedgeLabelValue("累計淨收租（已平倉）", HedgeFormat.signedMoney(cumulativeNetRent))
        HedgeLabelValue("結算回收", HedgeFormat.money(allocation.settlementReturn), emphasized = true)
        HedgeLabelValue(
            "　留存／買回／可花",
            "${HedgeFormat.money(allocation.rentKeep)}／${HedgeFormat.money(allocation.rentBuyBack)}／${HedgeFormat.money(allocation.rentSpend)}"
        )
        HedgeHint("結算回收 = 退回的預留金 ＋ 結算損益。虧滿由預留金付；沒被突破，預留金和租金都回來。")
        HedgeLabelValue("超過預留金的虧損", HedgeFormat.money(allocation.lossBeyondReserve))
        HedgeLabelValue(
            "虧損準備餘額",
            HedgeFormat.signedMoney(allocation.lossReserveBalance),
            valueColor = if (allocation.lossReserveBalance < 0L) error else Color.Unspecified
        )
        if (allocation.lossReserveBalance < 0L) {
            HedgeHint(
                "留存不夠付超過預留金的虧損，差 ${HedgeFormat.money(-allocation.lossReserveBalance)}，要從現貨取利補。",
                isError = true
            )
        }
        HorizontalDivider()
        HedgeLabelValue(
            "可花：應得／已花／已捐",
            "${HedgeFormat.money(allocation.spendShare)}／${HedgeFormat.money(allocation.spent)}／${HedgeFormat.money(allocation.donatedTotal)}"
        )
        HedgeLabelValue("可花欠額", HedgeFormat.signedMoney(allocation.spendOwed))
        HedgeLabelValue("買回現貨：應得／已記", "${HedgeFormat.money(allocation.buyBackShare)}／${HedgeFormat.money(allocation.boughtBack)}")
        HedgeLabelValue("買回現貨欠額", HedgeFormat.signedMoney(allocation.buyBackOwed))
        HedgeHint("記錄買回會一起記成現貨買進，只要記一次。")
        HedgeHint("可花不進空單取利的獎勵帳戶，另外記；從期貨帳戶出金時不要勾「空單取利出金」。")
        HorizontalDivider()
        val donation = allocation.donation
        Text("${donation.year} 年捐款", style = MaterialTheme.typography.titleSmall)
        HedgeLabelValue("已捐／目標", "${HedgeFormat.money(donation.donated)}／${HedgeFormat.money(donation.target)}", emphasized = true)
        HedgeLabelValue("今年還差", HedgeFormat.money(donation.remaining))
        HedgeHint("捐款從可花的錢裡出，不照比例自動分。")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { onRecord(OptionIncomeTransferKind.SPEND) }, modifier = Modifier.weight(1f)) {
                Text("記錄可花")
            }
            OutlinedButton(onClick = { onRecord(OptionIncomeTransferKind.BUY_BACK) }, modifier = Modifier.weight(1f)) {
                Text("記錄買回")
            }
            OutlinedButton(onClick = { onRecord(OptionIncomeTransferKind.DONATE) }, modifier = Modifier.weight(1f)) {
                Text("記錄捐款")
            }
        }
        transfers.forEach { transfer ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("${transfer.date}　${transfer.kind.label}　${HedgeFormat.money(transfer.amount)}", style = MaterialTheme.typography.bodyMedium)
                    if (transfer.note.isNotBlank()) HedgeHint(transfer.note)
                    if (transfer.kind == OptionIncomeTransferKind.BUY_BACK) {
                        when {
                            transfer.id in missingCoreTransferIds -> HedgeHint(
                                "現貨帳戶裡那筆買進已經被刪掉了，這筆還算在已記的買回裡；不要的話把這筆也刪掉。",
                                isError = true
                            )
                            transfer.coreTransactionId != null -> HedgeHint("已一起記成現貨買進")
                            else -> HedgeHint("舊紀錄，沒有連到現貨買進")
                        }
                    }
                }
                TextButton(onClick = { onDeleteTransfer(transfer) }) { Text("刪除") }
            }
        }
    }
}

@Composable
private fun SpreadRowItem(
    row: OptionSpreadRow,
    onClick: () -> Unit,
    onClose: (() -> Unit)?,
    onTakeProfit: () -> Unit
) {
    val spread = row.spread
    val figures = row.figures
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${spread.type.label}　${spread.sellStrike}／${spread.buyStrike} × ${spread.sets} 組",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleSmall
            )
            val pnl = spread.realizedPnl
            if (pnl != null) {
                Text(
                    HedgeFormat.signedMoney(pnl),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (pnl < 0L) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Text(
            "進場 ${spread.openDate}" + (spread.closeDate?.let { "　出場 $it" } ?: "") +
                "　收 ${HedgeFormat.priceInput(spread.premiumTimes100)} 點",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HedgeHint(
            "提前平倉門檻 ${HedgeFormat.priceInput(figures.earlyCloseThresholdTimes100)} 點　" +
                "最大虧損 ${HedgeFormat.money(figures.maxLoss)}　最大獲利 ${HedgeFormat.money(figures.maxProfit)}"
        )
        spread.takeProfitAmount?.let { amount ->
            val reserve = OptionTakeProfitCalculator.reserve(amount, figures.maxLoss)
            HedgeHint("${spread.takeProfitDate} 取利 ${HedgeFormat.money(amount)}：預留金 ${HedgeFormat.money(reserve)}、可用 ${HedgeFormat.money(amount - reserve)}")
        }
        if (spread.note.isNotBlank()) HedgeHint(spread.note)
        Row {
            TextButton(onClick = onTakeProfit) { Text(if (spread.hasTakenProfit) "改取利" else "取利") }
            onClose?.let { close ->
                TextButton(onClick = close) { Text("平倉") }
            }
        }
    }
}
