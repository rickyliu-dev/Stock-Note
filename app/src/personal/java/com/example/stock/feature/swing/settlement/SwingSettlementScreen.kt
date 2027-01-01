package com.example.stock.feature.swing.settlement

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.feature.swing.common.SwingFormat
import com.example.stock.feature.swing.common.SwingHint
import com.example.stock.feature.swing.common.SwingLabelValue
import com.example.stock.feature.swing.common.SwingNumberField
import com.example.stock.feature.swing.common.SwingScaffold
import com.example.stock.feature.swing.common.SwingSectionCard

/**
 * 結算頁（卡 41）：App 自動帶入的值都可以修改，下方即時顯示計算結果與提領分配，按儲存才寫入。
 * 新結算可以選擇同時在核心記一筆分紅提領出金；修改最後一季不會改核心的出金。
 */
@Composable
fun SwingSettlementScreen(
    onBack: () -> Unit,
    viewModel: SwingSettlementViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.saved) { if (state.saved) onBack() }

    val title = when (state.mode) {
        SwingSettlementMode.NEW -> if (state.isBackfill) "補登 ${state.quarter}" else "結算 ${state.quarter}"
        SwingSettlementMode.EDIT -> "修改 ${state.quarter}"
    }
    SwingScaffold(
        title = title,
        onBack = onBack,
        bottomBar = {
            if (!state.isLoading && state.loadError == null) {
                Surface(tonalElevation = 3.dp) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                        state.saveError?.let { SwingHint(it, isError = true) }
                        Button(
                            onClick = viewModel::save,
                            enabled = !state.isSaving && state.formError == null,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(if (state.mode == SwingSettlementMode.NEW) "確認結算" else "儲存修改") }
                    }
                }
            }
        }
    ) { padding ->
        when {
            state.isLoading -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }

            state.loadError != null -> Box(Modifier.fillMaxSize().padding(padding).padding(16.dp)) {
                SwingHint(state.loadError.orEmpty(), isError = true)
            }

            else -> SettlementContent(state, viewModel, Modifier.padding(padding))
        }
    }
}

@Composable
private fun SettlementContent(state: SwingSettlementUiState, viewModel: SwingSettlementViewModel, modifier: Modifier) {
    val form = state.form
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (state.isFirst) {
            SwingHint(
                when {
                    state.mode == SwingSettlementMode.EDIT -> "第一季：季初實質起點與前季欠帳可以改，之後的季會自動接上一季。"
                    state.startBaseDate != null ->
                        "這個帳戶的第一季：季初實質起點帶入 ${state.startBaseDate} 的錢，當季的入金算在新投入資金。不對可以改，之後的季會自動接上一季。"
                    else -> "第一季：季初實質起點與前季欠帳要手動輸入，之後的季會自動接上一季。"
                }
            )
            state.startBaseDate?.let { date ->
                if (state.startSellCost.amount != 0L) {
                    SwingHint("起點的庫存也先扣了賣出手續費和證交稅 ${SwingFormat.money(state.startSellCost.amount)}，和季末的算法一樣。")
                }
                SwingFormat.estimatedSellCost(state.startSellCost, date)?.let { SwingHint(it, isError = true) }
            }
        }
        SwingNumberField(form.startBase, { v -> viewModel.updateForm { it.copy(startBase = v) } }, "季初實質起點 B",
            enabled = state.isFirst, supportingText = if (state.isFirst) null else "上一季的季末留存")
        SwingNumberField(form.newCapital, { v -> viewModel.updateForm { it.copy(newCapital = v) } }, "當季新投入資金 C",
            signed = true, supportingText = when (state.movedStocks) {
                0L -> "入金 − 出金，不含分紅提領；可為負數"
                else -> "入金 − 出金，不含分紅提領；含換帳戶的股票（市值已預扣賣出手續費和稅） ${SwingFormat.signedMoney(state.movedStocks)}"
            })
        SwingNumberField(form.carriedDebt, { v -> viewModel.updateForm { it.copy(carriedDebt = v) } }, "前季累積欠帳分紅 E",
            enabled = state.isFirst, signed = true, supportingText = when {
                state.isFirst -> null
                state.debtRepaid != 0L -> "上一季的剩餘欠帳，已扣掉本季償還 ${SwingFormat.money(state.debtRepaid)}；負數代表多還了"
                else -> "上一季的剩餘欠帳"
            })
        when {
            state.endValuesMissing -> SwingHint("找不到季末的資產快照，請手動填季末現金與庫存價值（市值先扣掉賣出手續費和證交稅）。", isError = true)
            state.endValues != null -> SwingHint("季末現金與市值取自 ${state.endValues.date} 的資產快照，賣出手續費和稅照那天的收盤價算")
        }
        SwingNumberField(form.endCash, { v -> viewModel.updateForm { it.copy(endCash = v) } }, "季末帳戶現金 F", signed = true)
        // 修改已結算的季時不標「已預扣」：更新前結算的存的是還沒扣的市值
        val isEdit = state.mode == SwingSettlementMode.EDIT
        SwingNumberField(form.endHoldings, { v -> viewModel.updateForm { it.copy(endHoldings = v) } },
            if (isEdit) "季末庫存價值 G" else "季末庫存價值 G（已預扣）",
            supportingText = if (isEdit) "結算時存的數字，不會再扣一次" else state.endValues?.let { SwingFormat.sellCost(it) })
        state.endValues?.let { values ->
            SwingFormat.estimatedSellCost(values.sellCost, values.date)?.let { SwingHint(it, isError = true) }
        }
        SwingNumberField(form.benchmarkStart, { v -> viewModel.updateForm { it.copy(benchmarkStart = v) } },
            "0050 季初收盤價", decimal = true, supportingText = "上一季最後一個交易日；可留空")
        SwingNumberField(form.benchmarkEnd, { v -> viewModel.updateForm { it.copy(benchmarkEnd = v) } },
            "0050 季末收盤價", decimal = true, supportingText = "可留空")

        state.formError?.let { SwingHint(it, isError = true) }
        state.result?.let { result ->
            SwingSectionCard(title = "計算結果（分紅 ${SwingFormat.percent(state.profitShareBp)}、現金上限 ${SwingFormat.percent(state.cashCapBp)}）") {
                SwingLabelValue("成本防線 D", SwingFormat.money(result.costLine))
                SwingLabelValue("結算基底 H", SwingFormat.money(result.settlementBase))
                SwingLabelValue("溢出淨利潤 I", SwingFormat.money(result.excessProfit))
                SwingLabelValue("應分配分紅 J", SwingFormat.money(result.entitledDividend))
                SwingLabelValue("可提領 K", SwingFormat.money(result.withdrawable), emphasized = true)
                SwingLabelValue("季末留存 L", SwingFormat.money(result.retained))
                SwingLabelValue("剩餘欠帳 N", SwingFormat.money(result.remainingDebt))
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            SwingNumberField(form.withdrawn, { v -> viewModel.updateForm { it.copy(withdrawn = v) } }, "本季實際提領 M",
                modifier = Modifier.weight(1f), supportingText = "0 ～ 可提領 K")
            TextButton(onClick = viewModel::useWithdrawable) { Text("填入 K") }
        }
        if (state.mode == SwingSettlementMode.NEW) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = form.recordWithdrawal, onCheckedChange = { c -> viewModel.updateForm { it.copy(recordWithdrawal = c) } })
                Text("同時在核心記一筆分紅提領出金（今天）")
            }
        } else {
            SwingHint("修改不會改核心的出金；金額對不上時總覽頁會顯示警告。")
        }

        state.allocation?.takeIf { it.lines.isNotEmpty() }?.let { allocation ->
            SwingSectionCard(title = "提領分配") {
                allocation.lines.forEach { line ->
                    SwingLabelValue("${line.name}（${SwingFormat.percent(line.ratioBp)}）", SwingFormat.money(line.amount))
                }
                HorizontalDivider()
                SwingLabelValue("提領總和", SwingFormat.money(allocation.total))
                SwingLabelValue("取整後剩餘", SwingFormat.money(allocation.remainder))
            }
        }
    }
}
