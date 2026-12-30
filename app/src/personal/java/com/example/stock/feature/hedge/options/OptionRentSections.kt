package com.example.stock.feature.hedge.options

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import com.example.stock.core.ui.component.SelectChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.hedge.calc.OptionExpiryDefaults
import com.example.stock.core.domain.hedge.calc.OptionExpiryKindResolver
import com.example.stock.core.domain.hedge.calc.OptionIndexDistanceCalculator
import com.example.stock.core.domain.hedge.calc.OptionRiskBudgetCalculator
import com.example.stock.core.domain.hedge.calc.OptionSpreadCalculator
import com.example.stock.core.domain.hedge.calc.OptionStrikeSuggestionCalculator
import com.example.stock.core.domain.hedge.calc.OptionTakeProfitCalculator
import com.example.stock.core.domain.hedge.model.OptionBudgetStatus
import com.example.stock.core.domain.hedge.model.OptionEntry
import com.example.stock.core.domain.hedge.model.OptionExpiryKind
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.model.OptionIndexZone
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionRentOverview
import com.example.stock.core.domain.hedge.model.OptionReserveClear
import com.example.stock.core.domain.hedge.model.OptionRiskBudget
import com.example.stock.core.domain.hedge.model.OptionSideBudget
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeNumberField
import com.example.stock.feature.hedge.common.HedgeSectionCard
import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/**
 * 選擇權收租的各區塊（卡 57，架構第十五節）：風險預算、收租組數試算、取利與資金分配（預留金、留存、可花、買回現貨）、捐款、價差清單。
 * 避險頁改版（2026-12-14 設計稿）後，這些區塊放在避險頁「選擇權」分頁各摘要卡的詳細頁裡，原本的選擇權收租頁拿掉。
 * 損益在避險那個期貨帳戶裡；價差虧損和空單虧損一樣，由維持率補回與檢查點賣現貨先補期貨處理，這裡只記錄。
 * 不抓選擇權報價；預算不夠一組時只提醒，不擋新增（2026-12-14，小量試做）。
 */

/**
 * 持有部位詳細頁：加權指數、未平倉與已平倉的價差，按一筆可以修改，另有取利、平倉。
 * 2026-12-15：每組未平倉顯示指數離 SC／BC 幾點，碰到就變色；最大虧損合計放在這裡。
 * 2026-12-16：已平倉改成券商式精簡表格（OptionClosedTable），可切彙總／明細。
 * 2026-12-18：已平倉搬到取利與資金分配頁（OptionCashDetail），這裡只留未平倉。
 */
@Composable
fun OptionPositionsDetail(
    overview: OptionRentOverview,
    uiState: OptionRentUiState,
    dialogs: OptionRentDialogState,
    onRefreshIndex: () -> Unit
) {
    val index = uiState.index?.value
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        IndexSection(uiState, onRefreshIndex = onRefreshIndex, onManual = { dialogs.enteringIndex = true })
        Button(onClick = { dialogs.adding = true }, modifier = Modifier.fillMaxWidth()) { Text("新增價差") }
        HedgeSectionCard(title = "未平倉", info = OptionFormulaText.positions(overview.openRows, index, overview.config)) {
            if (overview.openRows.isEmpty()) {
                HedgeHint("沒有未平倉的價差。")
            } else {
                HedgeLabelValue("最大虧損合計", HedgeFormat.money(overview.openRows.sumOf { it.figures.maxLoss }))
            }
            overview.openRows.forEach { row ->
                HorizontalDivider()
                SpreadRowItem(
                    row = row,
                    index = index,
                    onClick = { dialogs.editingId = row.spread.id },
                    onClose = { dialogs.closingId = row.spread.id },
                    onTakeProfit = { dialogs.takingProfitId = row.spread.id }
                )
            }
            HedgeHint("Bear Call：指數碰到 SC 可以取利，碰到 BC 考慮提前平倉。Bull Put 看指數往下碰到 SP、BP。")
        }
    }
}

/** 加權指數：證交所公開即時行情，抓不到時手動輸入 */
@Composable
private fun IndexSection(uiState: OptionRentUiState, onRefreshIndex: () -> Unit, onManual: () -> Unit) {
    HedgeSectionCard(title = "加權指數") {
        val reading = uiState.index
        if (reading == null) {
            HedgeHint("還沒有指數。按「抓最新指數」，抓不到再手動輸入。")
        } else {
            HedgeLabelValue("指數", HedgeFormat.spotPrice(reading.value), emphasized = true)
            val source = when {
                reading.manual -> "手動輸入"
                reading.isPreviousClose -> "證交所，還沒開盤先用昨收" + (reading.quoteTime?.let { "（$it）" } ?: "")
                else -> "證交所" + (reading.quoteTime?.let { " $it" } ?: "")
            }
            HedgeHint(source)
        }
        uiState.indexError?.let { HedgeHint(it, isError = true) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onRefreshIndex, enabled = !uiState.isRefreshingIndex, modifier = Modifier.weight(1f)) {
                Text(if (uiState.isRefreshingIndex) "抓取中…" else "抓最新指數")
            }
            OutlinedButton(onClick = onManual, modifier = Modifier.weight(1f)) { Text("手動輸入") }
        }
    }
}

/**
 * 風險預算詳細頁：Call／Put 預算與組數試算。
 * @param today 試算的種類先帶今天新增時會帶的那一種（下一個週三）
 * @param index 加權指數，用來建議 SC／SP 點位；沒有時只提示
 */
@Composable
fun OptionBudgetDetail(overview: OptionRentOverview, today: LocalDate, index: BigDecimal? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BudgetSection(overview.budget, overview.config)
        TrialSection(overview.budget, overview.config, today, index)
    }
}

/**
 * 可用資金詳細頁：取利與資金分配。
 * 2026-12-18：已平倉的價差從持有部位頁搬到這裡，放在資金分配卡片下面。
 * 2026-12-23：可花紀錄從資金分配卡片移出來自己一張卡，改成和已平倉一樣的表格（OptionTransferTable），照年、月換頁。
 * 2026-12-30（Ricky）：這頁只留可花；能買回多少改看期貨分頁備用金池的「可買回」。
 */
@Composable
fun OptionCashDetail(
    overview: OptionRentOverview,
    dialogs: OptionRentDialogState,
    closedGrouped: Boolean,
    onClosedGroupedChange: (Boolean) -> Unit,
    transferGrouped: Boolean,
    onTransferGroupedChange: (Boolean) -> Unit
) {
    val transfers = overview.transfers.filter { it.kind == OptionIncomeTransferKind.SPEND }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 2026-12-18：「記錄取利」按鈕拿掉，取利從持有部位每組價差的「取利」按鈕記
        AllocationSection(
            overview = overview,
            onRecord = { dialogs.transferKind = it },
            onClearReserve = { dialogs.confirmClearReserve = true },
            onUndoClear = { dialogs.confirmUndoClear = it }
        )
        HedgeSectionCard(title = "可花紀錄") {
            if (transfers.isEmpty()) {
                HedgeHint("還沒有可花的紀錄。")
            } else {
                OptionTransferTable(
                    transfers = transfers,
                    grouped = transferGrouped,
                    onGroupedChange = onTransferGroupedChange,
                    onDelete = { dialogs.confirmDeleteTransfer = it }
                )
            }
        }
        HedgeSectionCard(title = "已平倉") {
            if (overview.closedRows.isEmpty()) {
                HedgeHint("還沒有已平倉的價差。")
            } else {
                OptionClosedTable(
                    rows = overview.closedRows,
                    grouped = closedGrouped,
                    onGroupedChange = onClosedGroupedChange,
                    onEdit = { dialogs.editingId = it.spread.id },
                    onTakeProfit = { dialogs.takingProfitId = it.spread.id }
                )
            }
        }
    }
}

/** 捐款詳細頁：今年已撥捐款與撥款紀錄（2026-12-15：記的是撥到捐款帳戶，不是真的捐出去） */
@Composable
fun OptionDonationDetail(overview: OptionRentOverview, dialogs: OptionRentDialogState) {
    val donation = overview.allocation.donation
    HedgeSectionCard(title = "${donation.year} 年捐款") {
        HedgeLabelValue("每年目標", HedgeFormat.money(donation.target))
        HedgeLabelValue("已撥捐款", HedgeFormat.money(donation.donated), emphasized = true)
        HedgeLabelValue("還差", HedgeFormat.money(donation.remaining))
        HedgeLabelValue("可花欠額（撥捐款從這裡出）", HedgeFormat.signedMoney(overview.allocation.spendOwed))
        HedgeHint("撥到捐款帳戶時記一筆，日期選在 ${donation.year} 年才算進這一年。錢從可花出，不照比例自動分。之後從捐款帳戶真的捐出去時不用再記。每年目標和從哪一年開始，在設定頁的「選擇權設定」改。")
        OutlinedButton(onClick = { dialogs.transferKind = OptionIncomeTransferKind.DONATE }, modifier = Modifier.fillMaxWidth()) {
            Text("記錄撥到捐款帳戶")
        }
        TransferList(
            transfers = overview.transfers.filter { it.kind == OptionIncomeTransferKind.DONATE },
            onDeleteTransfer = { dialogs.confirmDeleteTransfer = it }
        )
    }
}

/** 風險預算（追蹤表「收租部位紀錄」第 5 列）：Call 用長方名目、Put 用淨空單名目，分開算 */
@Composable
private fun BudgetSection(budget: OptionRiskBudget, config: OptionRentConfig) {
    HedgeSectionCard(title = "風險預算", info = OptionFormulaText.budget(budget, config)) {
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

/**
 * 收租組數試算：選 Call 或 Put 和種類，輸入寬度與兩腳點數，算每組最大虧損與那一邊還能開幾組。
 * 2026-12-15：有加權指數時先列建議的 SC／SP 點位（填了寬度連 BC／BP 一起列）。
 * 2026-12-30：點數改成兩腳分開填，最大獲利扣掉手續費和稅；手續費用設定裡那一種的。
 */
@Composable
private fun TrialSection(budget: OptionRiskBudget, config: OptionRentConfig, today: LocalDate, index: BigDecimal?) {
    var type by remember { mutableStateOf(OptionSpreadType.CALL) }
    var widthText by remember { mutableStateOf("") }
    var kind by remember {
        mutableStateOf(OptionExpiryKindResolver.resolve(OptionExpiryDefaults.nextWednesday(today)) ?: OptionExpiryKind.WEDNESDAY)
    }
    var sellPremiumText by remember { mutableStateOf("") }
    var buyPremiumText by remember { mutableStateOf("") }
    val width = widthText.replace(",", "").trim().toLongOrNull()?.takeIf { it > 0L }
    val feePerLot = config.feePerLot(kind)
    val entry = OptionEntryInput.parseOrNull(sellPremiumText, buyPremiumText, kind, feePerLot.toString())
    val remaining = budget.of(type).remaining
    HedgeSectionCard(
        title = "收租組數試算",
        info = OptionFormulaText.trial(type, width, entry?.takeIf { it.netPremiumTimes100 > 0L }, kind, remaining, config, index)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OptionSpreadType.entries.forEach { option ->
                SelectChip(
                    selected = type == option,
                    onClick = { type = option },
                    label = { Text(option.label) }
                )
            }
        }
        OptionKindChips(selected = kind, onSelect = { kind = it })
        HedgeNumberField(value = widthText, onValueChange = { widthText = it }, label = "寬度（點）")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HedgeNumberField(
                value = sellPremiumText,
                onValueChange = { sellPremiumText = it },
                label = "賣方點數",
                decimal = true,
                modifier = Modifier.weight(1f)
            )
            HedgeNumberField(
                value = buyPremiumText,
                onValueChange = { buyPremiumText = it },
                label = "買方點數",
                decimal = true,
                modifier = Modifier.weight(1f)
            )
        }
        StrikeSuggestionLine(type, index, config, width)
        if (width == null || entry == null) {
            HedgeHint("例如寬度 50 點、賣方 30 點、買方 18 點，收到 12 點。")
            return@HedgeSectionCard
        }
        if (entry.netPremiumTimes100 <= 0L) {
            HedgeHint("賣方點數要比買方點數高。", isError = true)
            return@HedgeSectionCard
        }
        val perSet = OptionSpreadCalculator.figures(width, entry, 1L, config.pointValue)
        HedgeLabelValue("收到點數", "${HedgeFormat.priceInput(entry.netPremiumTimes100)} 點")
        val sets = OptionRiskBudgetCalculator.setsAvailable(remaining, perSet.maxLoss)
        HedgeLabelValue("每組最大虧損", HedgeFormat.money(perSet.maxLoss))
        HedgeLabelValue("每組${OptionProfitText.label(perSet)}", HedgeFormat.money(perSet.maxProfit))
        HedgeHint("${kind.label}每口手續費 ${HedgeFormat.money(feePerLot)}，要改到選擇權設定。")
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
 * 資金分配（2026-12-14 決定，2026-12-23 改）：取利扣掉預留金後、和平倉退回的預留金都照取利可花比例分可花與買回；
 * 租金分留存、買回、可花。每筆照記錄當時的比例，改設定不影響以前的。捐款從可花出。
 * 2026-12-18 精簡：最上面只放可花欠額、買回現貨欠額（各配一個記錄按鈕）和虧損準備餘額；
 * 取利、退回的預留金、租金、應得／已花等數字收進「怎麼算的」，點開才看到（OptionAllocationStepsText）。計算不變。
 * 2026-12-24：虧損準備餘額可以歸零（只清帳面）；設定不留存、餘額又是 0 時那行藏起來。
 * 歸零紀錄和還原放在「怎麼算的」裡，那行藏起來後也找得到。
 * 2026-12-30（Ricky）：拿掉買回欠額和「記錄買回」。分給買回的錢滾回備用金池，「怎麼算的」照樣列出各是多少；以前的買回紀錄不顯示也不扣。
 */
@Composable
private fun AllocationSection(
    overview: OptionRentOverview,
    onRecord: (OptionIncomeTransferKind) -> Unit,
    onClearReserve: () -> Unit,
    onUndoClear: (OptionReserveClear) -> Unit
) {
    val allocation = overview.allocation
    val error = MaterialTheme.colorScheme.error
    var showingSteps by rememberSaveable { mutableStateOf(false) }
    HedgeSectionCard(title = "資金分配", info = OptionFormulaText.allocation(allocation, overview.config)) {
        OwedRow("可花欠額", allocation.spendOwed, "記錄可花") { onRecord(OptionIncomeTransferKind.SPEND) }
        if (allocation.spendOwed < 0L) {
            HedgeHint("可花多花了 ${HedgeFormat.money(-allocation.spendOwed)}。", isError = true)
        }
        if (overview.showsLossReserve) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                HedgeLabelValue(
                    "虧損準備餘額",
                    HedgeFormat.signedMoney(allocation.lossReserveBalance),
                    modifier = Modifier.weight(1f),
                    valueColor = if (allocation.lossReserveBalance < 0L) error else Color.Unspecified
                )
                if (allocation.lossReserveBalance > 0L) TextButton(onClick = onClearReserve) { Text("歸零") }
            }
        }
        if (allocation.lossReserveBalance < 0L) {
            HedgeHint(
                "留存不夠付超過預留金的虧損，差 ${HedgeFormat.money(-allocation.lossReserveBalance)}，要從現貨取利補。",
                isError = true
            )
        }
        HorizontalDivider()
        TextButton(onClick = { showingSteps = !showingSteps }) {
            Text(if (showingSteps) "收起「怎麼算的」" else "怎麼算的")
            Icon(
                imageVector = if (showingSteps) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                contentDescription = null
            )
        }
        if (showingSteps) {
            val text = OptionAllocationStepsText.of(allocation, overview.cumulativeNetRent)
            text.steps.forEachIndexed { i, step ->
                Text("${i + 1}. $step", style = MaterialTheme.typography.bodyMedium)
            }
            text.notes.forEach { HedgeHint(it) }
            overview.reserveClears.forEach { clear ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${clear.date}　虧損準備歸零 ${HedgeFormat.money(clear.amount)}",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    TextButton(onClick = { onUndoClear(clear) }) { Text("還原") }
                }
            }
        }
    }
}

/** 可花欠額：左邊大字數字，右邊記錄按鈕。負數（多花）用紅字 */
@Composable
private fun OwedRow(label: String, owed: Long, buttonLabel: String, onClick: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                HedgeFormat.signedMoney(owed),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = if (owed < 0L) MaterialTheme.colorScheme.error else Color.Unspecified
            )
        }
        Button(onClick = onClick) { Text(buttonLabel) }
    }
}

/**
 * 建議的 SC／SP 點位（2026-12-15）：指數 × (1 ± 履約價距離幅度)，Call 往上、Put 往下取到履約價間距（設定，預設 50 點）。
 * 有寬度時連買方一起列；沒有指數時提示去抓。
 */
@Composable
internal fun StrikeSuggestionLine(type: OptionSpreadType, index: BigDecimal?, config: OptionRentConfig, widthPoints: Long?) {
    val names = OptionLegNames.of(type)
    val suggestion = index?.let {
        OptionStrikeSuggestionCalculator.suggest(type, it, config.strikeDistanceBp, widthPoints, config.strikeIntervalPoints)
    }
    if (index == null || suggestion == null) {
        HedgeHint("有加權指數時，這裡會建議 ${names.sell} 點位。到「持有部位」抓最新指數或手動輸入。")
        return
    }
    HedgeLabelValue(
        "建議 ${names.sell}" + if (suggestion.buyStrike != null) "／${names.buy}" else "",
        suggestion.sellStrike.toString() + (suggestion.buyStrike?.let { "／$it" } ?: ""),
        emphasized = true
    )
    HedgeHint(StrikeSuggestionText.basis(suggestion, index, config.strikeDistanceBp))
}

/** 捐款紀錄清單，每筆可以刪（可花用 OptionTransferTable） */
@Composable
private fun TransferList(
    transfers: List<OptionIncomeTransfer>,
    onDeleteTransfer: (OptionIncomeTransfer) -> Unit
) {
    transfers.forEach { transfer ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${transfer.date}　${transfer.kind.label}　${HedgeFormat.money(transfer.amount)}", style = MaterialTheme.typography.bodyMedium)
                TransferHints(transfer)
            }
            TextButton(onClick = { onDeleteTransfer(transfer) }) { Text("刪除") }
        }
    }
}

@Composable
private fun SpreadRowItem(
    row: OptionSpreadRow,
    index: BigDecimal?,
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
            "進場 ${spread.openDate}" + (spread.expiryDate?.let { "　結算 $it" } ?: "") +
                (spread.entry?.let { "（${it.kind.label}）" } ?: "") +
                (spread.closeDate?.let { "　出場 $it" } ?: "") +
                (spread.entry?.let { "\n收 ${HedgeFormat.priceInput(spread.premiumTimes100)} 點（${legPremiums(it)}）" }
                    ?: "　收 ${HedgeFormat.priceInput(spread.premiumTimes100)} 點"),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        HedgeHint(
            "提前平倉門檻 ${HedgeFormat.priceInput(figures.earlyCloseThresholdTimes100)} 點　" +
                "最大虧損 ${HedgeFormat.money(figures.maxLoss)}"
        )
        HedgeHint(OptionProfitText.line(figures))
        if (index != null && spread.isOpen) IndexDistanceLines(spread, index)
        if (spread.isOpen && spread.expiryDate == null) HedgeHint("還沒填結算日，點這筆補上。")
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

/** 兩腳各自的點數：賣 40、買 25 */
internal fun legPremiums(entry: OptionEntry): String =
    "賣 ${HedgeFormat.priceInput(entry.sellPremiumTimes100)}、買 ${HedgeFormat.priceInput(entry.buyPremiumTimes100)}"

/** 指數離兩腳幾點；碰到賣方用橘字，碰到買方用紅字（狀態色，不跟主題換） */
@Composable
private fun IndexDistanceLines(spread: OptionSpread, index: BigDecimal) {
    val distance = OptionIndexDistanceCalculator.of(spread, index)
    val names = OptionLegNames.of(spread.type)
    val sellText = if (distance.toSell > 0L) {
        "離 ${names.sell} ${distance.toSell} 點"
    } else {
        "已碰到 ${names.sell}（超過 ${-distance.toSell} 點）" + if (spread.type == OptionSpreadType.CALL) "，可以取利" else ""
    }
    val buyText = if (distance.toBuy > 0L) {
        "離 ${names.buy} ${distance.toBuy} 點"
    } else {
        "已碰到 ${names.buy}（超過 ${-distance.toBuy} 點），考慮提前平倉"
    }
    val color = when (distance.zone) {
        OptionIndexZone.SAFE -> MaterialTheme.colorScheme.onSurface
        OptionIndexZone.SELL_TOUCHED -> Color(0xFFF57C00)
        OptionIndexZone.BUY_TOUCHED -> MaterialTheme.colorScheme.error
    }
    Text("$sellText　$buyText", style = MaterialTheme.typography.bodyMedium, color = color)
}
