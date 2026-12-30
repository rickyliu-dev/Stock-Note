package com.example.stock.feature.hedge.simulation

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.hedge.model.FuturesPriceSource
import com.example.stock.core.domain.hedge.model.HedgeBandStatus
import com.example.stock.core.domain.hedge.model.HedgeRatio
import com.example.stock.core.domain.hedge.model.HedgeSymbolRow
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeNumberField
import com.example.stock.feature.hedge.common.HedgeScaffold
import com.example.stock.feature.hedge.common.HedgeSectionCard

/**
 * 下跌獲利試算頁（輔助 B）：選擇 2（出金買現貨）、選擇 3（平倉鎖利）。
 * 只做試算；要執行仍要自己到期貨部位頁與核心記帳。
 */
@Composable
fun HedgeSimulationScreen(
    onBack: () -> Unit,
    viewModel: HedgeSimulationViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var selectedTab by remember { mutableIntStateOf(0) }
    var rowPickingSymbol by remember { mutableStateOf<Int?>(null) }

    HedgeScaffold(title = "下跌獲利試算", onBack = onBack) { padding ->
        if (uiState.overview == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@HedgeScaffold
        }
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            SecondaryTabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("選擇 2：買現貨") })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("選擇 3：平倉鎖利") })
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HedgeHint("只做試算，不會改動部位或交易。要執行請自己到期貨部位頁與首頁記帳。")
                if (selectedTab == 0) {
                    OptionTwoContent(
                        uiState = uiState,
                        onPickSymbol = { rowPickingSymbol = it },
                        onAmountChange = viewModel::updateAmount,
                        onRemove = viewModel::removePurchase,
                        onAdd = viewModel::addPurchase
                    )
                } else {
                    OptionThreeContent(uiState = uiState, onLotsChange = viewModel::updateCloseLots)
                }
            }
        }
    }

    rowPickingSymbol?.let { key ->
        SymbolPickerDialog(
            candidates = uiState.candidates,
            accountNames = uiState.accountNames,
            onDismiss = { rowPickingSymbol = null },
            onPick = { candidate ->
                viewModel.selectSymbol(key, candidate)
                rowPickingSymbol = null
            }
        )
    }
}

@Composable
private fun OptionTwoContent(
    uiState: HedgeSimulationUiState,
    onPickSymbol: (Int) -> Unit,
    onAmountChange: (Int, String) -> Unit,
    onRemove: (Int) -> Unit,
    onAdd: () -> Unit
) {
    val overview = uiState.overview ?: return
    HedgeSectionCard(title = "要買的標的") {
        // 上限是備用金池的可買回（2026-12-30：溢出的錢扣掉還沒花的可花），先用現金帳戶、不夠才從期貨出金
        overview.reservePool?.let { pool ->
            HedgeLabelValue(
                "可買回",
                when {
                    pool.gap > 0L -> "0（還差 ${HedgeFormat.money(pool.gap)} 才到目標）"
                    pool.buyable == 0L && pool.difference > 0L -> "0（溢出的先留給可花）"
                    else -> HedgeFormat.money(pool.buyable)
                }
            )
            HedgeHint("現金帳戶 ${HedgeFormat.money(pool.cashTotal)}，期貨可出金 ${HedgeFormat.money(pool.withdrawable)}")
            if (!pool.hasMarginRecord) HedgeHint("尚未輸入維持率，只算現金帳戶。")
        }
        uiState.purchases.forEach { row ->
            val candidate = uiState.candidates.firstOrNull { it.accountId == row.accountId && it.symbol == row.symbol }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f).clickable { onPickSymbol(row.key) }.padding(vertical = 4.dp)) {
                    Text(
                        text = row.symbol ?: "選擇標的",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    HedgeHint(candidateHint(row, candidate, uiState.candidates, uiState.accountNames))
                }
                HedgeNumberField(
                    value = row.amountText,
                    onValueChange = { onAmountChange(row.key, it) },
                    label = "金額（元）",
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onRemove(row.key) }) {
                    Icon(Icons.Default.Close, contentDescription = "移除")
                }
            }
        }
        OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Add, contentDescription = null)
            Text("  新增要買的標的")
        }
    }

    uiState.optionTwoError?.let { HedgeHint(it, isError = true) }
    uiState.optionTwoResult?.let { result ->
        HedgeSectionCard(title = "試算結果") {
            HedgeLabelValue("買進合計", "${HedgeFormat.money(result.totalAmount)}／可買回 ${HedgeFormat.money(result.buyable)}")
            HedgeLabelValue("現金帳戶／期貨出金", "${HedgeFormat.money(result.fromCash)}／${HedgeFormat.money(result.fromWithdraw)}")
            if (result.withdrawExceedsBase) {
                HedgeHint("先顧維持率：現在最多拿 ${HedgeFormat.money(result.safeToTake)}，買這麼多會壓低維持率。", isError = true)
            }
            HedgeLabelValue("避險基礎", "${HedgeFormat.money(result.baseBefore)} → ${HedgeFormat.money(result.baseAfter)}")
            HedgeHint("加權後增加 ${HedgeFormat.money(result.addedBase)}")
            HedgeLabelValue("淨空單名目", HedgeFormat.money(result.netShortNotional))
            HorizontalDivider()
            RatioChange(before = result.ratioBefore, after = result.ratioAfter)
        }
    }
}

@Composable
private fun OptionThreeContent(uiState: HedgeSimulationUiState, onLotsChange: (String) -> Unit) {
    val eligibility = uiState.eligibility ?: return
    HedgeSectionCard(title = "是否開放") {
        val perLot = eligibility.perLotRatio
        HedgeLabelValue("每口佔避險基礎", perLot?.let { HedgeFormat.percent(it, decimals = 2) } ?: "—")
        HedgeLabelValue("開放門檻", "≤ ${HedgeFormat.bp(eligibility.thresholdBp)}")
        if (eligibility.isOpen) {
            Text("已開放：一口佔比夠小，可以考慮平倉鎖利", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        } else {
            Text("未開放", fontWeight = FontWeight.Bold)
            HedgeHint(
                if (perLot == null) {
                    "算不出每口名目（沒有空單、沒有現價，或多種契約並存），無法判斷。"
                } else {
                    "一口佔避險基礎超過門檻，平一口比例變動太大。"
                }
            )
        }
    }

    HedgeSectionCard(title = "試算平倉") {
        HedgeLabelValue("可平的空單", "${uiState.closableLots} 口")
        HedgeHint("平倉順序：近月先，同月份裡進場最早的先（和期貨帳戶一致）。未開放時也可以試算看看。")
        HedgeNumberField(value = uiState.closeLotsText, onValueChange = onLotsChange, label = "平倉口數")
        uiState.optionThreeError?.let { HedgeHint(it, isError = true) }
    }

    uiState.optionThreeResult?.let { result ->
        HedgeSectionCard(title = "試算結果") {
            result.portions.forEach { portion ->
                HedgeLabelValue(
                    "${portion.position.contractCode} ${HedgeFormat.contractMonth(portion.position.contractMonth)}（${portion.position.openDate} 進場）",
                    "平 ${portion.lots} 口 @ ${HedgeFormat.price(portion.price.priceTimes100)}"
                )
                if (portion.price.source == FuturesPriceSource.OPEN_PRICE) {
                    HedgeHint("無現價，鎖定獲利為 0", isError = true)
                }
            }
            HorizontalDivider()
            HedgeLabelValue("鎖定獲利（未扣手續費稅）", HedgeFormat.signedMoney(result.lockedProfit), emphasized = true)
            HedgeHint("鎖定的獲利出金後回到現金帳戶（說明書 v0.6），用途自由：買現貨、補保證金或花用。")
            HedgeLabelValue("淨空單名目", "${HedgeFormat.money(result.netShortBefore)} → ${HedgeFormat.money(result.netShortAfter)}")
            RatioChange(before = result.ratioBefore, after = result.ratioAfter)
        }
    }
}

@Composable
private fun RatioChange(before: HedgeRatio, after: HedgeRatio) {
    HedgeLabelValue(
        "避險比例",
        "${before.ratio?.let { HedgeFormat.percent(it) } ?: "—"} → ${after.ratio?.let { HedgeFormat.percent(it) } ?: "—"}",
        emphasized = true
    )
    HedgeLabelValue("區間狀態", "${bandLabel(before.status)} → ${bandLabel(after.status)}")
}

@Composable
private fun SymbolPickerDialog(
    candidates: List<HedgeSymbolRow>,
    accountNames: Map<Long, String>,
    onDismiss: () -> Unit,
    onPick: (HedgeSymbolRow) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("選擇要買的標的") },
        text = {
            if (candidates.isEmpty()) {
                HedgeHint("新台幣帳戶裡沒有持股可以選。")
            } else {
                LazyColumn {
                    items(candidates, key = { "${it.accountId}-${it.symbol}" }) { candidate ->
                        ListItem(
                            headlineContent = { Text("${candidate.symbol} ${candidate.name}") },
                            overlineContent = { Text(accountNames[candidate.accountId].orEmpty()) },
                            supportingContent = {
                                Text(
                                    if (candidate.includeInExposure) {
                                        "權重 ${HedgeFormat.weight(candidate.weightTimes100)}"
                                    } else {
                                        "沒勾選計入避險，買了不會增加避險基礎"
                                    }
                                )
                            },
                            modifier = Modifier.clickable { onPick(candidate) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

/** 標的下方的說明：帳戶、權重，或為什麼不計入 */
private fun candidateHint(
    row: PurchaseInput,
    candidate: HedgeSymbolRow?,
    candidates: List<HedgeSymbolRow>,
    accountNames: Map<Long, String>
): String = when {
    row.symbol == null -> "按這裡選"
    candidate == null -> "目前沒有這檔持股，買了不會增加避險基礎"
    !candidate.includeInExposure -> "沒勾選計入避險，權重視為 0"
    else -> {
        val sameSymbolInOtherAccounts = candidates.count { it.symbol == candidate.symbol } > 1
        val weight = "權重 ${HedgeFormat.weight(candidate.weightTimes100)}"
        if (sameSymbolInOtherAccounts) "$weight（${accountNames[candidate.accountId].orEmpty()}）" else weight
    }
}

private fun bandLabel(status: HedgeBandStatus): String = when (status) {
    HedgeBandStatus.NO_BASE -> "沒有基礎"
    HedgeBandStatus.NO_SHORT -> "無空單"
    HedgeBandStatus.BELOW -> "低於區間"
    HedgeBandStatus.IN_BAND -> "區間內"
    HedgeBandStatus.ABOVE -> "高於區間"
}
