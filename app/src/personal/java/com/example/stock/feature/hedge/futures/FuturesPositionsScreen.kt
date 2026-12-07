package com.example.stock.feature.hedge.futures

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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
import com.example.stock.core.ui.theme.LossColor
import com.example.stock.core.ui.theme.ProfitColor
import com.example.stock.feature.hedge.common.HedgeConfirmDialog
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.core.domain.hedge.calc.ExpiredPositionDetector
import com.example.stock.core.domain.hedge.calc.SettlementDateCalculator
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeScaffold
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime

/**
 * 期貨部位頁（避險功能架構 8.3）：未平倉／已平倉清單、新增、編輯、平倉、刪除，
 * 以及依「契約＋月份」輸入手動現價。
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

    var formToEdit by remember { mutableStateOf<FuturesPositionForm?>(null) }
    var positionToClose by remember { mutableStateOf<FuturesPosition?>(null) }
    var positionToDelete by remember { mutableStateOf<FuturesPosition?>(null) }
    var contractMonthToPrice by remember { mutableStateOf<Pair<String, String>?>(null) }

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

            when {
                uiState.isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                selectedTab == 0 -> OpenPositionList(
                    uiState = uiState,
                    onEditPrice = { code, month -> contractMonthToPrice = code to month },
                    onClose = { positionToClose = it },
                    onEdit = { formToEdit = FuturesPositionForm.from(it) },
                    onDelete = { positionToDelete = it }
                )

                else -> ClosedPositionList(
                    closed = uiState.closed,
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

    positionToClose?.let { position ->
        ClosePositionDialog(
            position = position,
            prefill = ExpiredPositionDetector.closePrefill(
                position = position,
                today = uiState.today,
                quote = uiState.quotes.firstOrNull {
                    it.contractCode == position.contractCode && it.contractMonth == position.contractMonth
                }
            ),
            onDismiss = { positionToClose = null },
            spec = uiState.specs.firstOrNull { it.code == position.contractCode },
            onConfirm = { lotsText, date, priceText, feeText, taxText, onResult ->
                viewModel.closePosition(position.id, lotsText, date, priceText, feeText, taxText) { error ->
                    onResult(error)
                    if (error == null) positionToClose = null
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

    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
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
        }
        items(uiState.open, key = { it.position.id }) { valuation ->
            PositionCard(valuation = valuation, today = uiState.today) {
                TextButton(onClick = { onClose(valuation.position) }) { Text("平倉") }
                TextButton(onClick = { onEdit(valuation.position) }) { Text("編輯") }
                TextButton(onClick = { onDelete(valuation.position) }) {
                    Text("刪除", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun ClosedPositionList(
    closed: List<FuturesPositionValuation>,
    onEdit: (FuturesPosition) -> Unit,
    onDelete: (FuturesPosition) -> Unit
) {
    if (closed.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            HedgeHint("還沒有已平倉的部位。")
        }
        return
    }
    LazyColumn(
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(closed, key = { it.position.id }) { valuation ->
            PositionCard(valuation = valuation) {
                TextButton(onClick = { onEdit(valuation.position) }) { Text("編輯") }
                TextButton(onClick = { onDelete(valuation.position) }) {
                    Text("刪除", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun PositionCard(
    valuation: FuturesPositionValuation,
    today: LocalDate? = null,
    actions: @Composable () -> Unit
) {
    val position = valuation.position
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "${position.contractCode} ${HedgeFormat.contractMonth(position.contractMonth)}　" +
                    "${sideLabel(position.side)} ${position.lots} 口",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            HedgeLabelValue("進場", "${position.openDate}　${HedgeFormat.price(position.openPriceTimes100)}")
            // 雜項 21：已過預估結算日仍未平倉（只提示，名目與比例照樣計入）
            if (today != null && ExpiredPositionDetector.isExpired(position, today)) {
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
                valuation.profit?.let { HedgeLabelValue("未實現損益", HedgeFormat.signedMoney(it), valueColor = profitColor(it)) }
            } else {
                val closePrice = position.closePriceTimes100
                if (position.closeDate != null && closePrice != null) {
                    HedgeLabelValue("出場", "${position.closeDate}　${HedgeFormat.price(closePrice)}")
                }
                HedgeLabelValue(
                    "手續費＋稅",
                    HedgeFormat.money(position.openFeeAndTax + (position.closeFeeAndTax ?: 0L))
                )
                valuation.profit?.let { HedgeLabelValue("已實現損益", HedgeFormat.signedMoney(it), valueColor = profitColor(it)) }
            }

            if (position.note.isNotBlank()) HedgeHint(position.note)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                actions()
            }
        }
    }
}

private fun sideLabel(side: FuturesSide): String = when (side) {
    FuturesSide.SHORT -> "空"
    FuturesSide.LONG -> "多"
}

/** 台股慣例：賺錢紅色、賠錢綠色 */
private fun profitColor(profit: Long): Color = when {
    profit > 0 -> ProfitColor
    profit < 0 -> LossColor
    else -> Color.Unspecified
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
