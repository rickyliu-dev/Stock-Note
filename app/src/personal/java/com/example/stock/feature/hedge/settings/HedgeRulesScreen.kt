package com.example.stock.feature.hedge.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.ui.component.AutoSaveNote
import com.example.stock.core.ui.component.dialog.DiscardChangesDialog
import com.example.stock.core.ui.theme.SettingHeader
import com.example.stock.feature.hedge.common.HedgeConfirmDialog
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeNumberField
import com.example.stock.feature.hedge.common.HedgeScaffold

/**
 * 規則參數頁（避險功能架構 5.5、8.4）：編輯區間、目標、觸發幅度、維持率門檻，
 * 旁邊顯示預設值，可以恢復預設。
 * 雜項 15：沒有「儲存」按鈕，離開時（返回鍵、系統返回）自動儲存；有欄位不合法時問「放棄修改？」。
 */
@Composable
fun HedgeRulesScreen(
    onBack: () -> Unit,
    viewModel: HedgeRulesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showResetConfirm by remember { mutableStateOf(false) }
    val rules = uiState.rules

    // 資料庫裡的規則變了（例如恢復預設）就重新帶入輸入欄位
    var editingForm by remember(rules) { mutableStateOf(rules?.let { HedgeRulesForm.from(it) }) }
    var error by remember(rules) { mutableStateOf<String?>(null) }
    var discardReason by remember { mutableStateOf<String?>(null) }

    // 雜項 15：離開時先驗證並儲存，成功才離開；不合法時問「放棄修改？」
    val saveAndExit: () -> Unit = {
        val current = editingForm
        if (current == null) {
            onBack()
        } else {
            viewModel.save(current) { result ->
                if (result == null) onBack() else {
                    error = result
                    discardReason = result
                }
            }
        }
    }
    BackHandler(onBack = saveAndExit)

    HedgeScaffold(title = "規則參數", onBack = saveAndExit) { padding ->
        val form = editingForm
        if (rules == null || form == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@HedgeScaffold
        }
        val defaults = HedgeRules.DEFAULT

        fun update(newForm: HedgeRulesForm) {
            editingForm = newForm
            error = null
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingHeader("避險比例")
            HedgeNumberField(
                value = form.lowerBandText,
                onValueChange = { update(form.copy(lowerBandText = it)) },
                label = "區間下限（%）",
                decimal = true,
                supportingText = "低於就加空。預設 ${HedgeFormat.bp(defaults.lowerBandBp)}"
            )
            HedgeNumberField(
                value = form.targetText,
                onValueChange = { update(form.copy(targetText = it)) },
                label = "目標（%）",
                decimal = true,
                supportingText = "調整時拉回這裡附近。預設 ${HedgeFormat.bp(defaults.targetBp)}"
            )
            HedgeNumberField(
                value = form.upperBandText,
                onValueChange = { update(form.copy(upperBandText = it)) },
                label = "區間上限（%）",
                decimal = true,
                supportingText = "高於就減空。預設 ${HedgeFormat.bp(defaults.upperBandBp)}"
            )

            SettingHeader("檢查點")
            HedgeNumberField(
                value = form.rebalanceTriggerText,
                onValueChange = { update(form.copy(rebalanceTriggerText = it)) },
                label = "市值變動觸發幅度（%）",
                decimal = true,
                supportingText = "加權市值較上次再平衡變動達到這個幅度算檢查點。預設 ${HedgeFormat.bp(defaults.rebalanceTriggerBp)}"
            )

            SettingHeader("維持率")
            HedgeNumberField(
                value = form.maintenanceFloorText,
                onValueChange = { update(form.copy(maintenanceFloorText = it)) },
                label = "下限（%）",
                supportingText = "低於必補。預設 ${defaults.maintenanceFloorPct}%"
            )
            HedgeNumberField(
                value = form.maintenanceBaseText,
                onValueChange = { update(form.copy(maintenanceBaseText = it)) },
                label = "基準（%）",
                supportingText = "超過的部分才算可出金。預設 ${defaults.maintenanceBasePct}%"
            )
            HedgeNumberField(
                value = form.withdrawTriggerText,
                onValueChange = { update(form.copy(withdrawTriggerText = it)) },
                label = "出金門檻（%）",
                supportingText = "達到這個維持率就出金降回基準，要大於基準。預設 ${defaults.withdrawTriggerPct}%"
            )

            SettingHeader("建議口數的預設契約")
            HedgeHint("沒有任何空單時，建議口數用這個契約算。預設 ${defaults.defaultContractCode}")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                uiState.specs.forEach { spec ->
                    FilterChip(
                        selected = form.defaultContractCode == spec.code,
                        onClick = { update(form.copy(defaultContractCode = spec.code)) },
                        label = { Text("${spec.code} ${spec.displayName}") }
                    )
                }
            }

            SettingHeader("備用金池與加空資金")
            HedgeNumberField(
                value = form.reserveTargetText,
                onValueChange = { update(form.copy(reserveTargetText = it)) },
                label = "備用金池目標（% 避險基礎）",
                decimal = true,
                supportingText = "目標值 T = 避險基礎 × 這個比例。預設 ${HedgeFormat.bp(defaults.reserveTargetBp)}"
            )
            OutlinedTextField(
                value = form.sellSymbol,
                onValueChange = { update(form.copy(sellSymbol = it)) },
                label = { Text("資金不夠時可賣出的標的") },
                supportingText = { Text("預設 ${defaults.sellSymbol}") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            HedgeNumberField(
                value = form.sellCapText,
                onValueChange = { update(form.copy(sellCapText = it)) },
                label = "賣出上限（%）",
                decimal = true,
                supportingText = "最多賣掉這個標的持股市值的幾 %。預設 ${HedgeFormat.bp(defaults.sellCapBp)}"
            )

            SettingHeader("上漲重置")
            HedgeNumberField(
                value = form.resetSellBelowTargetText,
                onValueChange = { update(form.copy(resetSellBelowTargetText = it)) },
                label = "重置賣出比例：未達目標（%）",
                decimal = true,
                supportingText = "總池低於 T 時，賣出增加金額的這個比例。預設 ${HedgeFormat.bp(defaults.resetSellBelowTargetBp)}"
            )
            HedgeNumberField(
                value = form.resetSellAtTargetText,
                onValueChange = { update(form.copy(resetSellAtTargetText = it)) },
                label = "重置賣出比例：已達目標（%）",
                decimal = true,
                supportingText = "總池已達 T 時，賣出增加金額的這個比例。預設 ${HedgeFormat.bp(defaults.resetSellAtTargetBp)}"
            )

            SettingHeader("下跌獲利試算")
            OutlinedTextField(
                value = form.defaultBuySymbol,
                onValueChange = { update(form.copy(defaultBuySymbol = it)) },
                label = { Text("選擇 2 預設買進的標的") },
                supportingText = { Text("試算時第一列自動帶入。預設 ${defaults.defaultBuySymbol}") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            HedgeNumberField(
                value = form.optionThreeMaxText,
                onValueChange = { update(form.copy(optionThreeMaxText = it)) },
                label = "選擇 3 開放門檻（%）",
                decimal = true,
                supportingText = "每口名目 ÷ 避險基礎不超過這個比例才開放平倉鎖利。預設 ${HedgeFormat.bp(defaults.optionThreeMaxBp)}"
            )

            SettingHeader("空單取利獎勵")
            HedgeNumberField(
                value = form.shortProfitRewardText,
                onValueChange = { update(form.copy(shortProfitRewardText = it)) },
                label = "自我獎勵比例 X（%）",
                supportingText = "空單取利出金時，X% 進獎勵帳戶（只能花、不進待分配），其餘回現金帳戶。0–100，預設 ${defaults.shortProfitRewardPct}%"
            )

            error?.let { HedgeHint(it, isError = true) }

            OutlinedButton(
                onClick = { showResetConfirm = true },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) {
                Text("恢復預設")
            }
            AutoSaveNote()
        }
    }

    discardReason?.let { reason ->
        DiscardChangesDialog(
            reason = reason,
            onDiscard = {
                discardReason = null
                onBack()
            },
            onStay = { discardReason = null }
        )
    }

    if (showResetConfirm) {
        HedgeConfirmDialog(
            title = "恢復預設？",
            message = "區間、目標、觸發幅度、維持率門檻、資金試算與下跌獲利試算的參數都會改回預設值。",
            confirmText = "恢復預設",
            onConfirm = {
                viewModel.resetToDefault()
                showResetConfirm = false
            },
            onDismiss = { showResetConfirm = false }
        )
    }
}
