package com.example.stock.feature.hedge.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeRoutes
import com.example.stock.feature.hedge.common.HedgeScaffold
import com.example.stock.feature.hedge.common.HedgeSectionCard
import com.example.stock.feature.hedge.options.OptionRentDialogs
import com.example.stock.feature.hedge.options.OptionRentViewModel
import com.example.stock.feature.hedge.options.rememberOptionRentDialogState

/**
 * 避險設定頁（避險頁改版設計稿）：設好就很少動的項目都收在這裡，主畫面只留日常操作。
 * 從避險頁右上角的齒輪進來。
 * 主題顏色在 2026-12-18 搬到 App 主設定（整個 App 一起換），這裡不再有。
 */
@Composable
fun HedgeSettingsScreen(
    onBack: () -> Unit,
    onNavigate: (route: String) -> Unit,
    optionViewModel: OptionRentViewModel = hiltViewModel()
) {
    val optionUiState by optionViewModel.uiState.collectAsStateWithLifecycle()
    val optionDialogs = rememberOptionRentDialogState()

    HedgeScaffold(title = "避險設定", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
            ) {
                Column {
                    SettingsItem("避險標的", "勾選計入避險的現貨與權重") { onNavigate(HedgeRoutes.SYMBOLS) }
                    HorizontalDivider()
                    SettingsItem("現金帳戶", "勾選參與避險備用金池的現金帳戶") { onNavigate(HedgeRoutes.CASH_ACCOUNTS) }
                    HorizontalDivider()
                    SettingsItem("規則參數", "區間、目標、觸發幅度、維持率門檻") { onNavigate(HedgeRoutes.RULES) }
                    HorizontalDivider()
                    SettingsItem("契約設定", "契約乘數與每口原始保證金") { onNavigate(HedgeRoutes.CONTRACTS) }
                    HorizontalDivider()
                    SettingsItem("維持率通知", "期貨估算維持率、質押維持率跨線時推通知") { onNavigate(HedgeRoutes.ALERTS) }
                    HorizontalDivider()
                    SettingsItem("決策紀錄", "切換空單比例、出金門檻預設組的時間和原因") { onNavigate(HedgeRoutes.DECISIONS) }
                    HorizontalDivider()
                    SettingsItem("選擇權設定", "取利倍數、分配比例、捐款目標") {
                        if (optionUiState.overview != null) optionDialogs.showConfig = true
                    }
                }
            }

            HedgeSectionCard(title = "報價說明") {
                HedgeHint("避險頁的「更新報價」一次更新所有帳戶的持股、0050 與期貨價格；首頁的更新只包含目前帳戶，其他帳戶與 0050 的報價可能是舊的。")
                HedgeHint("平常不會自動更新現貨報價；打開「維持率通知」時，日盤每 30 分鐘會在背景更新一次。")
                HedgeHint("期貨價格：交易時段（日盤、夜盤）每分鐘自動更新即時價，收盤後用當天結算價；打開避險頁或首頁更新時也會一起更新，原始保證金每小時最多更新一次。資料來源：臺灣期貨交易所")
            }
        }
    }

    OptionRentDialogs(state = optionDialogs, uiState = optionUiState, viewModel = optionViewModel)
}

@Composable
private fun SettingsItem(title: String, description: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(description) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        modifier = Modifier.clickable(onClick = onClick)
    )
}
