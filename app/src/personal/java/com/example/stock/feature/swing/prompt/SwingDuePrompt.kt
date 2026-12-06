package com.example.stock.feature.swing.prompt

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.feature.swing.common.SwingFormat
import com.example.stock.feature.swing.common.SwingHint
import com.example.stock.feature.swing.common.SwingLabelValue
import com.example.stock.feature.swing.common.SwingNumberField
import com.example.stock.feature.swing.common.SwingRoutes
import com.example.stock.navigation.AccountPrompt
import javax.inject.Inject

/**
 * 季結算到期詢問（卡 41）：進入波段帳戶時，有已結束還沒結算的季就跳出對話框，
 * 問要不要現在記錄提領與金額。由 SwingModule 用 @IntoSet 放進核心的 Set<AccountPrompt>。
 */
class SwingDuePrompt @Inject constructor() : AccountPrompt {

    @Composable
    override fun Content(accountId: Long, onNavigate: (String) -> Unit) {
        val viewModel: SwingDuePromptViewModel = hiltViewModel()
        val state by viewModel.uiState.collectAsStateWithLifecycle()

        LaunchedEffect(accountId) { viewModel.onAccountEntered(accountId) }

        val draft = state.draft ?: return
        val result = draft.result
        val missingValues = draft.endValuesDate == null
        AlertDialog(
            onDismissRequest = {},
            title = { Text("${draft.quarter} 季結算") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SwingHint("${draft.quarter} 已經結束。要現在記錄提領嗎？確認後會在這個帳戶記一筆今天的出金。")
                    SwingLabelValue("應分配分紅 J", SwingFormat.money(result.entitledDividend))
                    SwingLabelValue("可提領 K", SwingFormat.money(result.withdrawable), emphasized = true)
                    if (missingValues) {
                        SwingHint("找不到季末的資產快照，請按「查看／修改數值」手動填寫。", isError = true)
                    } else {
                        SwingNumberField(
                            value = state.amount,
                            onValueChange = viewModel::setAmount,
                            label = "提領金額",
                            supportingText = "0 ～ ${SwingFormat.money(result.withdrawable)}；沒領的部分轉成下季欠帳"
                        )
                    }
                    state.error?.let { SwingHint(it, isError = true) }
                    TextButton(onClick = {
                        // 進結算頁處理，回到首頁時不再重問這一次
                        viewModel.dismiss()
                        onNavigate(SwingRoutes.settle(draft.quarter))
                    }) { Text("查看／修改數值") }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::confirm, enabled = !state.isSaving && !missingValues) { Text("確認") }
            },
            dismissButton = {
                TextButton(onClick = viewModel::dismiss) { Text("取消") }
            }
        )
    }
}
