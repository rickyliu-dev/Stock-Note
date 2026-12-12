package com.example.stock.feature.setting.display

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.ViewAgenda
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.core.ui.theme.SettingHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DisplaySettingsScreen(
    onBack: () -> Unit,
    viewModel: DisplaySettingsViewModel = hiltViewModel()
) {
    val showLastUpdateTime by viewModel.showLastUpdateTime.collectAsStateWithLifecycle()
    val showQuoteLabel by viewModel.showQuoteLabel.collectAsStateWithLifecycle()
    val compactTransactionCard by viewModel.compactTransactionCard.collectAsStateWithLifecycle()
    val showLotProfit by viewModel.showLotProfit.collectAsStateWithLifecycle()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("顯示設定") },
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
            SettingHeader(
                text = "首頁",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
            DisplaySwitchItem(
                title = "最後更新時間",
                description = "在持股清單上方顯示報價最後更新的時間",
                icon = Icons.Default.Schedule,
                checked = showLastUpdateTime,
                onCheckedChange = viewModel::setShowLastUpdateTime
            )
            DisplaySwitchItem(
                title = "報價來源標籤",
                description = "在持股的股價旁標示盤中、收盤等報價來源",
                icon = Icons.Default.Sell,
                checked = showQuoteLabel,
                onCheckedChange = viewModel::setShowQuoteLabel
            )

            SettingHeader(
                text = "交易紀錄",
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            )
            DisplaySwitchItem(
                title = "交易紀錄精簡排版",
                description = "單價、股數與金額排成一排，卡片較矮",
                icon = Icons.Default.ViewAgenda,
                checked = compactTransactionCard,
                onCheckedChange = viewModel::setCompactTransactionCard
            )
            DisplaySwitchItem(
                title = "每筆買入的預估損益",
                description = "像券商庫存明細，在還沒賣掉的買入紀錄顯示預估損益（扣賣出手續費與稅，不含息）",
                icon = Icons.AutoMirrored.Filled.ShowChart,
                checked = showLotProfit,
                onCheckedChange = viewModel::setShowLotProfit
            )
        }
    }
}

@Composable
private fun DisplaySwitchItem(
    title: String,
    description: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(description) },
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        trailingContent = {
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        },
        modifier = Modifier.clickable { onCheckedChange(!checked) }
    )
}
