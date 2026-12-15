package com.example.stock.feature.setting.dividend

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.ui.theme.SettingHeader

/**
 * 設定 →「配息提醒」（2026-12-15）：總開關，加上要看哪幾種提醒。
 * 期貨部位除息扣款只有 Pro 顯示。總開關關掉時，下面的勾選先保留、只是不能改。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DividendReminderSettingsScreen(
    onBack: () -> Unit,
    viewModel: DividendReminderSettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings = uiState.settings

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("配息提醒") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            ListItem(
                headlineContent = { Text("開啟配息提醒") },
                supportingContent = { Text("依證交所除權除息預告，在 App 裡提示；不發手機通知") },
                trailingContent = { Switch(checked = settings.enabled, onCheckedChange = viewModel::setEnabled) },
                modifier = Modifier.clickable { viewModel.setEnabled(!settings.enabled) }
            )

            SettingHeader(
                text = "要看哪幾種提醒",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
            ReminderTypeItem(
                title = "快除息",
                description = "持股兩週內要除息，預估可領多少；顯示在首頁",
                checked = settings.upcoming,
                enabled = settings.enabled,
                onCheckedChange = viewModel::setUpcoming
            )
            ReminderTypeItem(
                title = "已除息，記得記股息",
                description = "除息後兩個月內還沒記這檔的現金股息；顯示在首頁",
                checked = settings.record,
                enabled = settings.enabled,
                onCheckedChange = viewModel::setRecord
            )
            if (uiState.showFuturesOption) {
                ReminderTypeItem(
                    title = "期貨部位除息扣款",
                    description = "股票期貨（例如 SRF）跨過除息日，提醒權益數會被扣或加多少、記得填除息扣款；顯示在避險頁期貨分頁",
                    checked = settings.futures,
                    enabled = settings.enabled,
                    onCheckedChange = viewModel::setFutures
                )
            }
        }
    }
}

@Composable
private fun ReminderTypeItem(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    ListItem(
        headlineContent = { Text(title, color = color) },
        supportingContent = { Text(description) },
        leadingContent = { Checkbox(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled) },
        modifier = if (enabled) Modifier.clickable { onCheckedChange(!checked) } else Modifier
    )
}
