package com.example.stock.feature.hedge.futures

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
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import com.example.stock.core.domain.hedge.model.FuturesManualPrice
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesPriceSource
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.ui.component.jsonSaver
import com.example.stock.core.ui.theme.LossColor
import com.example.stock.core.ui.theme.ProfitColor
import com.example.stock.feature.hedge.common.HedgeConfirmDialog
import com.example.stock.feature.hedge.common.HedgeDisplayModeToggle
import com.example.stock.feature.hedge.common.HedgeHeaderCell
import com.example.stock.feature.hedge.common.hedgeProfitColor
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.core.domain.hedge.calc.ExpiredPositionDetector
import com.example.stock.core.domain.hedge.calc.FuturesClosedPaging
import com.example.stock.core.domain.hedge.calc.FuturesPositionGrouping
import com.example.stock.core.domain.hedge.calc.HedgeMonthPaging
import com.example.stock.core.domain.hedge.calc.SettlementDateCalculator
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeMonthPager
import com.example.stock.feature.hedge.common.hedgePageTitle
import com.example.stock.feature.hedge.common.HedgeScaffold
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime

/**
 * 期貨部位頁（避險功能架構 8.3）：未平倉／已平倉清單、新增、編輯、平倉、刪除，
 * 以及依「契約＋月份」輸入手動現價。清單是券商式精簡表格，可切換彙總／明細（雜項 28）。
 * 2026-12-25：已平倉照平倉日期換頁，彙總一頁一年、明細一頁一個月（和選擇權已平倉一樣）。
 */
@Composable
fun FuturesPositionsScreen(
    onBack: () -> Unit,
    viewModel: FuturesPositionsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // 雜項 24 第二段：看得到這頁的時候，期貨交易時段每 1 分鐘更新即時價；離開或切到背景就停止
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner, viewModel) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) { viewModel.pollFuturesIntraday() }
    }
    var selectedTab by remember { mutableIntStateOf(0) }

    var formToEdit by rememberSaveable(stateSaver = jsonSaver<FuturesPositionForm?>()) { mutableStateOf<FuturesPositionForm?>(null) }
    // 記 id 不記整筆：App 在背景被收掉再回來時，平倉對話框才開得回來
    var positionIdToClose by rememberSaveable { mutableStateOf<Long?>(null) }
    var positionToDelete by remember { mutableStateOf<FuturesPosition?>(null) }
    var contractMonthToPrice by rememberSaveable { mutableStateOf<Pair<String, String>?>(null) }

    HedgeScaffold(
        title = "期貨部位",
        onBack = onBack,
        floatingActionButton = {
            if (uiState.specs.isNotEmpty()) {
                FloatingActionButton(onClick = {
                    formToEdit = FuturesPositionForm(
                        contractCode = uiState.specs.first().code,
                        contractMonth = "",
                        openDate = uiState.today
                    )
                }) {
                    Icon(Icons.Default.Add, contentDescription = "新增部位")
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SecondaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("未平倉（${uiState.open.size}）") }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("已平倉（${uiState.closed.size}）") }
                )
            }

            if (!uiState.isLoading) {
                HedgeDisplayModeToggle(
                    grouped = uiState.grouped,
                    onGroupedChange = viewModel::setGrouped,
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 8.dp)
                )
            }

            when {
                uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                selectedTab == 0 -> OpenPositionList(
                    uiState = uiState,
                    onEditPrice = { code, month -> contractMonthToPrice = code to month },
                    onClose = { positionIdToClose = it.id },
                    onEdit = { formToEdit = FuturesPositionForm.from(it) },
                    onDelete = { positionToDelete = it }
                )

                else -> ClosedPositionList(
                    uiState = uiState,
                    onEdit = { formToEdit = FuturesPositionForm.from(it) },
                    onDelete = { positionToDelete = it }
                )
            }
        }
    }

    formToEdit?.let { form ->
        FuturesPositionDialog(
            initial = form,
            specs = uiState.specs,
            onDismiss = { formToEdit = null },
            onConfirm = { edited, onResult ->
                viewModel.savePosition(edited) { error ->
                    onResult(error)
                    if (error == null) formToEdit = null
                }
            }
        )
    }

    uiState.open.firstOrNull { it.position.id == positionIdToClose }?.position?.let { position ->
        ClosePositionDialog(
            position = position,
            prefill = ExpiredPositionDetector.closePrefill(
                position = position,
                today = uiState.today,
                quote = uiState.quotes.firstOrNull {
                    it.contractCode == position.contractCode && it.contractMonth == position.contractMonth
                }
            ),
            onDismiss = { positionIdToClose = null },
            spec = uiState.specs.firstOrNull { it.code == position.contractCode },
            onConfirm = { lotsText, date, priceText, feeText, taxText, onResult ->
                viewModel.closePosition(position.id, lotsText, date, priceText, feeText, taxText) { error ->
                    onResult(error)
                    if (error == null) positionIdToClose = null
                }
            }
        )
    }

    positionToDelete?.let { position ->
        HedgeConfirmDialog(
            title = "刪除這筆部位？",
            message = "${position.contractCode} ${HedgeFormat.contractMonth(position.contractMonth)} " +
                "${sideLabel(position.side)} ${position.lots} 口。刪除後無法復原；如果是要出場，請改用「平倉」。",
            onConfirm = {
                viewModel.deletePosition(position.id)
                positionToDelete = null
            },
            onDismiss = { positionToDelete = null }
        )
    }

    contractMonthToPrice?.let { (code, month) ->
        ManualPriceDialog(
            contractCode = code,
            contractMonth = month,
            currentPriceTimes100 = uiState.manualPrices
                .firstOrNull { it.contractCode == code && it.contractMonth == month }?.priceTimes100,
            onDismiss = { contractMonthToPrice = null },
            onClear = {
                viewModel.clearManualPrice(code, month)
                contractMonthToPrice = null
            },
            onConfirm = { priceText, onResult ->
                viewModel.setManualPrice(code, month, priceText) { error ->
                    onResult(error)
                    if (error == null) contractMonthToPrice = null
                }
            }
        )
    }
}

@Composable
private fun OpenPositionList(
    uiState: FuturesPositionsUiState,
    onEditPrice: (contractCode: String, contractMonth: String) -> Unit,
    onClose: (FuturesPosition) -> Unit,
    onEdit: (FuturesPosition) -> Unit,
    onDelete: (FuturesPosition) -> Unit
) {
    if (uiState.open.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            HedgeHint("沒有未平倉的部位。按右下角的 ＋ 新增。")
        }
        return
    }

    // 同一個「契約＋月份」只要輸入一次現價
    val contractMonths = uiState.open
        .map { it.position.contractCode to it.position.contractMonth }
        .distinct()

    PositionTable(
        valuations = uiState.open,
        grouped = uiState.grouped,
        isOpenTab = true,
        today = uiState.today,
        topContent = {
            Card(modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("現價（依契約月份）", style = MaterialTheme.typography.titleSmall)
                    contractMonths.forEach { (code, month) ->
                        val sample = uiState.open.first {
                            it.position.contractCode == code && it.position.contractMonth == month
                        }
                        val manual = uiState.manualPrices.firstOrNull {
                            it.contractCode == code && it.contractMonth == month
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("$code ${HedgeFormat.contractMonth(month)}　${priceText(sample)}")
                                HedgeHint(priceSourceText(sample, manual, uiState.today))
                            }
                            TextButton(onClick = { onEditPrice(code, month) }) { Text("輸入現價") }
                        }
                    }
                }
            }
        },
        totalContent = { TotalRow(uiState.open, "未實現損益合計") }
    ) { position ->
        TextButton(onClick = { onClose(position) }) { Text("平倉") }
        TextButton(onClick = { onEdit(position) }) { Text("編輯") }
        TextButton(onClick = { onDelete(position) }) {
            Text("刪除", color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun ClosedPositionList(
    uiState: FuturesPositionsUiState,
    onEdit: (FuturesPosition) -> Unit,
    onDelete: (FuturesPosition) -> Unit
) {
    if (uiState.closed.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            HedgeHint("還沒有已平倉的部位。")
        }
        return
    }
    // null = 最新的月份，這樣平倉到新月份時會直接看到；彙總和明細共用，切換時停在同一年
    var selectedMonth by rememberSaveable { mutableStateOf<String?>(null) }
    val months = remember(uiState.closed) { FuturesClosedPaging.months(uiState.closed) }
    val current = HedgeMonthPaging.currentMonth(months, selectedMonth) ?: return
    val page = HedgeMonthPaging.page(months, current, byYear = uiState.grouped)
    val pageRows = remember(uiState.closed, page) { FuturesClosedPaging.rowsOf(uiState.closed, page) }

    PositionTable(
        valuations = pageRows,
        grouped = uiState.grouped,
        isOpenTab = false,
        today = uiState.today,
        topContent = {
            HedgeMonthPager(
                current = current,
                byYear = uiState.grouped,
                page = page,
                onSelect = { month -> selectedMonth = month.takeIf { it != months.first() } }
            )
        },
        totalContent = {
            // 只有一頁時和全部合計一樣，不重複列
            if (page.isOnlyPage) {
                TotalRow(uiState.closed, "已實現損益合計")
            } else {
                TotalRow(
                    valuations = uiState.closed,
                    label = "全部已實現損益合計",
                    pageRows = pageRows,
                    pageLabel = "${hedgePageTitle(current, byYear = uiState.grouped)}合計"
                )
            }
        }
    ) { position ->
        TextButton(onClick = { onEdit(position) }) { Text("編輯") }
        TextButton(onClick = { onDelete(position) }) {
            Text("刪除", color = MaterialTheme.colorScheme.error)
        }
    }
}

/**
 * 券商式的精簡表格（雜項 28）：一筆（或彙總後一組）一列，
 * 欄位是買賣、商品、口數、價格、損益；點一下展開日期、手續費和操作按鈕。
 * 彙總模式點開一組會列出組成它的各筆，各筆再點開才有操作按鈕。
 */
@Composable
private fun PositionTable(
    valuations: List<FuturesPositionValuation>,
    grouped: Boolean,
    isOpenTab: Boolean,
    today: LocalDate,
    topContent: @Composable () -> Unit,
    totalContent: @Composable () -> Unit,
    actions: @Composable (FuturesPosition) -> Unit
) {
    val expanded = remember { mutableStateMapOf<String, Boolean>() }
    val groups = remember(valuations, grouped) {
        if (grouped) FuturesPositionGrouping.group(valuations) else emptyList()
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 88.dp)
    ) {
        item(key = "top") { topContent() }
        item(key = "header") { TableHeader(isOpenTab) }

        if (grouped) {
            groups.forEach { group ->
                val key = "g:${group.contractCode}:${group.contractMonth}:${group.side}"
                item(key = key) {
                    val isExpanded = expanded[key] == true
                    CompactRow(
                        side = group.side,
                        contractCode = group.contractCode,
                        contractMonth = group.contractMonth,
                        lots = group.lots,
                        openPriceTimes100 = group.avgOpenPriceTimes100,
                        closePriceTimes100 = group.avgClosePriceTimes100,
                        isOpen = isOpenTab,
                        profit = group.profit,
                        warn = group.members.any { isWarning(it, today) },
                        expandHint = if (isExpanded) "收合" else "${group.members.size} 筆",
                        onClick = { expanded[key] = !isExpanded }
                    )
                }
                if (expanded[key] == true) {
                    items(group.members, key = { "gm:${it.position.id}" }) { valuation ->
                        val memberKey = "p:${valuation.position.id}"
                        val memberExpanded = expanded[memberKey] == true
                        Column(modifier = Modifier.padding(start = 12.dp)) {
                            ValuationRow(
                                valuation = valuation,
                                isOpen = isOpenTab,
                                today = today,
                                isExpanded = memberExpanded,
                                onClick = { expanded[memberKey] = !memberExpanded },
                                actions = actions
                            )
                        }
                    }
                }
                item(key = "$key:div") { HorizontalDivider() }
            }
        } else {
            items(valuations, key = { "p:${it.position.id}" }) { valuation ->
                val key = "p:${valuation.position.id}"
                val isExpanded = expanded[key] == true
                ValuationRow(
                    valuation = valuation,
                    isOpen = isOpenTab,
                    today = today,
                    isExpanded = isExpanded,
                    onClick = { expanded[key] = !isExpanded },
                    actions = actions
                )
                HorizontalDivider()
            }
        }

        item(key = "total") { totalContent() }
    }
}

@Composable
private fun TableHeader(isOpen: Boolean) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HedgeHeaderCell("買賣", SIDE_WEIGHT)
            HedgeHeaderCell("商品", PRODUCT_WEIGHT)
            HedgeHeaderCell("口數", LOTS_WEIGHT, TextAlign.End)
            HedgeHeaderCell(if (isOpen) "成交價" else "進／出場價", PRICE_WEIGHT, TextAlign.End)
            HedgeHeaderCell(if (isOpen) "未實現損益" else "已實現損益", PROFIT_WEIGHT, TextAlign.End)
        }
        HorizontalDivider()
    }
}

/** 明細的一列：精簡列＋點開後的細節 */
@Composable
private fun ValuationRow(
    valuation: FuturesPositionValuation,
    isOpen: Boolean,
    today: LocalDate,
    isExpanded: Boolean,
    onClick: () -> Unit,
    actions: @Composable (FuturesPosition) -> Unit
) {
    val position = valuation.position
    Column {
        CompactRow(
            side = position.side,
            contractCode = position.contractCode,
            contractMonth = position.contractMonth,
            lots = position.lots,
            openPriceTimes100 = position.openPriceTimes100,
            closePriceTimes100 = position.closePriceTimes100,
            isOpen = isOpen,
            profit = valuation.profit,
            warn = isWarning(valuation, today),
            expandHint = null,
            onClick = onClick
        )
        if (isExpanded) PositionDetails(valuation, today, actions)
    }
}

@Composable
private fun CompactRow(
    side: FuturesSide,
    contractCode: String,
    contractMonth: String,
    lots: Long,
    openPriceTimes100: Long,
    closePriceTimes100: Long?,
    isOpen: Boolean,
    profit: Long?,
    warn: Boolean,
    expandHint: String?,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = tradeSideLabel(side),
            modifier = Modifier.weight(SIDE_WEIGHT),
            color = sideColor(side),
            fontWeight = FontWeight.Bold
        )
        Column(modifier = Modifier.weight(PRODUCT_WEIGHT)) {
            Text(
                text = if (warn) "$contractCode ⚠" else contractCode,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = expandHint?.let { "${HedgeFormat.contractMonth(contractMonth)}・$it" }
                    ?: HedgeFormat.contractMonth(contractMonth),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        Text(
            text = lots.toString(),
            modifier = Modifier.weight(LOTS_WEIGHT),
            textAlign = TextAlign.End,
            style = MaterialTheme.typography.bodyMedium
        )
        Column(modifier = Modifier.weight(PRICE_WEIGHT), horizontalAlignment = Alignment.End) {
            Text(HedgeFormat.price(openPriceTimes100), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            if (!isOpen && closePriceTimes100 != null) {
                Text(
                    text = HedgeFormat.price(closePriceTimes100),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
        Text(
            text = profit?.let { HedgeFormat.signedMoney(it) } ?: "—",
            modifier = Modifier.weight(PROFIT_WEIGHT),
            textAlign = TextAlign.End,
            color = profit?.let { hedgeProfitColor(it) } ?: Color.Unspecified,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/** 點開一筆之後的細節：日期、手續費、現價、名目、提示和操作按鈕 */
@Composable
private fun PositionDetails(
    valuation: FuturesPositionValuation,
    today: LocalDate,
    actions: @Composable (FuturesPosition) -> Unit
) {
    val position = valuation.position
    Column(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        HedgeLabelValue("進場", "${position.openDate}　${HedgeFormat.price(position.openPriceTimes100)}")
        // 雜項 21：已過預估結算日仍未平倉（只提示，名目與比例照樣計入）
        if (position.isOpen && ExpiredPositionDetector.isExpired(position, today)) {
            HedgeHint(
                "已過結算日（預估 ${SettlementDateCalculator.settlementDate(position.contractMonth)}）仍未平倉，請按「平倉」記錄。",
                isError = true
            )
        }

        if (valuation.isUncomputable) {
            // 契約設定被刪掉了：不能用猜的乘數算，直接提示
            HedgeHint("找不到契約「${position.contractCode}」的設定，無法計算名目與損益。請到契約設定補上。", isError = true)
        } else if (position.isOpen) {
            HedgeLabelValue("現價", priceText(valuation))
            valuation.notional?.let { HedgeLabelValue("名目", HedgeFormat.money(it)) }
        } else {
            val closePrice = position.closePriceTimes100
            if (position.closeDate != null && closePrice != null) {
                HedgeLabelValue("出場", "${position.closeDate}　${HedgeFormat.price(closePrice)}")
            }
        }
        HedgeLabelValue(
            "手續費＋稅",
            HedgeFormat.money(position.openFeeAndTax + (position.closeFeeAndTax ?: 0L))
        )
        if (position.dividendAdjustment != 0L) {
            // 2026-12-15：跨過除息日，損益已經扣掉（空單）或加上（多單）這筆
            HedgeLabelValue(
                if (position.side == FuturesSide.SHORT) "除息扣款（已算進損益）" else "除息入帳（已算進損益）",
                HedgeFormat.money(position.dividendAdjustment)
            )
        }

        if (position.note.isNotBlank()) HedgeHint(position.note)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            actions(position)
        }
    }
}

/** 最下面：損益合計。有換頁時（[pageLabel]）先列這一頁的合計，再列全部的 */
@Composable
private fun TotalRow(
    valuations: List<FuturesPositionValuation>,
    label: String,
    pageRows: List<FuturesPositionValuation> = emptyList(),
    pageLabel: String? = null
) {
    val total = FuturesPositionGrouping.totalProfit(valuations)
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 12.dp)) {
        if (pageLabel != null) {
            val pageTotal = FuturesPositionGrouping.totalProfit(pageRows)
            HedgeLabelValue(
                label = pageLabel,
                value = HedgeFormat.signedMoney(pageTotal),
                valueColor = hedgeProfitColor(pageTotal)
            )
        }
        HedgeLabelValue(
            label = label,
            value = HedgeFormat.signedMoney(total),
            valueColor = hedgeProfitColor(total),
            emphasized = true
        )
        if (FuturesPositionGrouping.hasUncomputable(valuations)) {
            HedgeHint("有部位找不到契約設定，沒有算進合計。", isError = true)
        }
    }
}

/** 列上要不要加 ⚠：已過結算日還沒平倉，或找不到契約設定 */
private fun isWarning(valuation: FuturesPositionValuation, today: LocalDate): Boolean =
    valuation.isUncomputable ||
        (valuation.position.isOpen && ExpiredPositionDetector.isExpired(valuation.position, today))

/** 表格裡用券商的說法：多單＝買、空單＝賣 */
private fun tradeSideLabel(side: FuturesSide): String = when (side) {
    FuturesSide.LONG -> "買"
    FuturesSide.SHORT -> "賣"
}

/** 台股慣例：買紅、賣綠 */
private fun sideColor(side: FuturesSide): Color = when (side) {
    FuturesSide.LONG -> ProfitColor
    FuturesSide.SHORT -> LossColor
}

private const val SIDE_WEIGHT = 0.7f
private const val PRODUCT_WEIGHT = 1.6f
private const val LOTS_WEIGHT = 0.6f
private const val PRICE_WEIGHT = 1.7f
private const val PROFIT_WEIGHT = 1.7f

private fun sideLabel(side: FuturesSide): String = when (side) {
    FuturesSide.SHORT -> "空"
    FuturesSide.LONG -> "多"
}

private fun priceText(valuation: FuturesPositionValuation): String =
    valuation.price?.let { HedgeFormat.price(it.priceTimes100) } ?: "—"

/** 現價的來源說明：手動（x 天前輸入）／0050 概估／無現價 */
private fun priceSourceText(
    valuation: FuturesPositionValuation,
    manual: FuturesManualPrice?,
    today: LocalDate
): String = when (valuation.price?.source) {
    FuturesPriceSource.MANUAL -> {
        val days = manual?.updatedAt
            ?.toLocalDateTime(TimeZone.currentSystemDefault())?.date
            ?.daysUntil(today)
        when {
            days == null -> "手動"
            days <= 0 -> "手動（今天輸入）"
            else -> "手動（$days 天前輸入）"
        }
    }
    FuturesPriceSource.AUTO -> {
        val price = valuation.price
        val date = price?.quoteDate?.let { "${it.monthNumber}/${it.dayOfMonth}" }.orEmpty()
        if (price?.isSettlement == false) {
            // 雜項 24 第二段：MIS 盤中／夜盤成交價，顯示抓到的時間
            val time = price.fetchedAt?.toLocalDateTime(TimeZone.currentSystemDefault())?.time
                ?.let { "%02d:%02d".format(it.hour, it.minute) }
            if (time != null) "期交所即時價（$time 更新）" else "期交所 $date 成交價"
        } else {
            "期交所 $date 結算價"
        }
    }
    FuturesPriceSource.PROXY -> "${valuation.spec?.proxySymbol.orEmpty()} 概估"
    FuturesPriceSource.OPEN_PRICE -> "無現價（暫時用進場價，未實現損益為 0）"
    null -> "找不到契約設定"
}
