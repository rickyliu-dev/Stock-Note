package com.example.stock.feature.hedge.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.domain.hedge.model.HedgeThemeColor
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeRoutes
import com.example.stock.feature.hedge.common.HedgeScaffold
import com.example.stock.feature.hedge.common.HedgeSectionCard
import com.example.stock.feature.hedge.common.HedgeThemeViewModel
import com.example.stock.feature.hedge.common.swatch
import com.example.stock.feature.hedge.options.OptionRentDialogs
import com.example.stock.feature.hedge.options.OptionRentViewModel
import com.example.stock.feature.hedge.options.rememberOptionRentDialogState

/**
 * 避險設定頁（避險頁改版設計稿）：設好就很少動的項目都收在這裡，主畫面只留日常操作。
 * 從避險頁右上角的齒輪進來。
 *
 * @param themeOwner 主題 ViewModel 掛的地方（避險 GRAPH），和外層的主題共用同一份
 */
@Composable
fun HedgeSettingsScreen(
    onBack: () -> Unit,
    onNavigate: (route: String) -> Unit,
    themeOwner: ViewModelStoreOwner,
    optionViewModel: OptionRentViewModel = hiltViewModel()
) {
    val themeViewModel: HedgeThemeViewModel = hiltViewModel(themeOwner)
    val theme by themeViewModel.theme.collectAsStateWithLifecycle()
    val optionUiState by optionViewModel.uiState.collectAsStateWithLifecycle()
    val optionDialogs = rememberOptionRentDialogState()
    var showThemePicker by remember { mutableStateOf(false) }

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
                    SettingsItem("選擇權設定", "取利倍數、分配比例、捐款目標") {
                        if (optionUiState.overview != null) optionDialogs.showConfig = true
                    }
                    HorizontalDivider()
                    SettingsItem(
                        "主題顏色",
                        theme?.label ?: "墨綠／石墨灰／深藍／紫"
                    ) { showThemePicker = true }
                }
            }

            HedgeSectionCard(title = "報價說明") {
                HedgeHint("避險頁的「更新報價」一次更新所有帳戶的持股、0050 與期貨價格；首頁的更新只包含目前帳戶，其他帳戶與 0050 的報價可能是舊的。")
                HedgeHint("不會自動更新現貨報價，維持「每週開一次、手動更新」。")
                HedgeHint("期貨價格：交易時段（日盤、夜盤）每分鐘自動更新即時價，收盤後用當天結算價；打開避險頁或首頁更新時也會一起更新，原始保證金每小時最多更新一次。資料來源：臺灣期貨交易所")
            }
        }
    }

    if (showThemePicker) {
        ThemePickerDialog(
            current = theme ?: HedgeThemeColor.DEFAULT,
            onDismiss = { showThemePicker = false },
            onPick = { picked ->
                themeViewModel.setTheme(picked)
                showThemePicker = false
            }
        )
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

/** 四種主題顏色；選了馬上存起來，整組避險畫面一起換 */
@Composable
private fun ThemePickerDialog(
    current: HedgeThemeColor,
    onDismiss: () -> Unit,
    onPick: (HedgeThemeColor) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("主題顏色") },
        text = {
            Column {
                HedgeThemeColor.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(selected = option == current, role = Role.RadioButton, onClick = { onPick(option) }),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        RadioButton(selected = option == current, onClick = null)
                        Box(Modifier.size(20.dp).background(option.swatch(), CircleShape))
                        Text(option.label)
                    }
                }
                HedgeHint("只換避險這組畫面的主色與底色；維持率、比例、缺口的狀態色不變。")
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("關閉") } }
    )
}
