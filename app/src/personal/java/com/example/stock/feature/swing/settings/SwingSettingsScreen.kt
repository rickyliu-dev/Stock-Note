package com.example.stock.feature.swing.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.ui.component.AutoSaveNote
import com.example.stock.core.ui.component.dialog.DiscardChangesDialog
import com.example.stock.core.domain.swing.model.SwingAccount
import com.example.stock.feature.swing.common.SwingHint
import com.example.stock.feature.swing.common.SwingNumberField
import com.example.stock.feature.swing.common.SwingScaffold
import com.example.stock.feature.swing.common.SwingSectionCard

/**
 * 季結算設定頁（卡 41）：選波段帳戶、分紅比例、現金提領上限、提領分配項目。
 * 改比例不影響已結算的季度（結算時已凍結）。
 */
@Composable
fun SwingSettingsScreen(
    onBack: () -> Unit,
    viewModel: SwingSettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var discardReason by remember { mutableStateOf<String?>(null) }

    // 雜項 15：離開時先驗證並儲存，成功才離開；不合法時問「放棄修改？」
    val saveAndExit: () -> Unit = {
        viewModel.save { error -> if (error == null) onBack() else discardReason = error }
    }
    BackHandler(onBack = saveAndExit)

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

    SwingScaffold(
        title = "季結算設定",
        onBack = saveAndExit
    ) { padding ->
        if (state.isLoading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@SwingScaffold
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SwingSectionCard(title = "波段帳戶") {
                SwingHint("只能選新台幣、有開現金管理的帳戶。選了之後，切換到這個帳戶時會詢問到期的季結算。" +
                    "每個帳戶的結算分開算：換成別的帳戶會從它自己的第一季開始，原本帳戶的紀錄留著，換回來就接著算。")
                AccountOption(name = "不選", selected = state.accountId == null, enabled = true) { viewModel.selectAccount(null) }
                state.accounts.forEach { account ->
                    AccountOption(
                        name = account.name,
                        reason = disabledReason(account),
                        selected = state.accountId == account.id,
                        enabled = account.canBeSwingAccount
                    ) { viewModel.selectAccount(account.id) }
                }
            }
            SwingSectionCard(title = "比例") {
                SwingNumberField(state.profitSharePercent, viewModel::setProfitShare, "分紅比例（%）", decimal = true,
                    supportingText = "溢出淨利潤 × 這個比例 ＝ 本季分紅")
                SwingNumberField(state.cashCapPercent, viewModel::setCashCap, "現金提領上限（%）", decimal = true,
                    supportingText = "最多提領季末現金的這個比例")
                SwingHint("改這裡和下面的提領分配，只影響之後結算的季；已經結算的照當時的比例。")
            }
            SwingSectionCard(title = "提領分配（合計 100%）") {
                state.buckets.forEach { bucket ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bucket.name,
                            onValueChange = { v -> viewModel.updateBucket(bucket.key) { it.copy(name = v) } },
                            label = { Text("項目") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        SwingNumberField(
                            value = bucket.percent,
                            onValueChange = { v -> viewModel.updateBucket(bucket.key) { it.copy(percent = v) } },
                            label = "%",
                            decimal = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { viewModel.removeBucket(bucket.key) }) {
                            Icon(Icons.Default.Delete, contentDescription = "刪除 ${bucket.name}")
                        }
                    }
                }
                OutlinedButton(onClick = viewModel::addBucket) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Text(" 新增項目")
                }
            }
            state.error?.let { SwingHint(it, isError = true) }
            AutoSaveNote()
        }
    }
}

private fun disabledReason(account: SwingAccount): String? = when {
    account.currency != "TWD" -> "非新台幣帳戶"
    !account.cashManagementEnabled -> "沒有開現金管理"
    else -> null
}

@Composable
private fun AccountOption(name: String, selected: Boolean, enabled: Boolean, reason: String? = null, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.5f)
            .selectable(selected = selected, enabled = enabled, onClick = onSelect),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onSelect, enabled = enabled)
        Column {
            Text(name)
            reason?.let { SwingHint(it) }
        }
    }
}
