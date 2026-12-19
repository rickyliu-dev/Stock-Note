package com.example.stock.feature.asset

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.feature.hedge.common.HedgeScaffold
import com.example.stock.feature.hedge.common.HedgeTabSwitcher
import com.example.stock.feature.hedge.debt.DebtsContent
import com.example.stock.feature.hedge.totalasset.TotalAssetContent

private enum class AssetTab(val label: String) { TOTAL("整體資產"), DEBT("負債") }

/**
 * 資產頁（2026-12-18，只有 Pro）：兩個分頁。
 * - 整體資產：期貨權益＋現金＋選的帳戶股票現值，負債與淨值，區間漲跌圖
 * - 負債：質押和貸款紀錄；右下角新增，右上角齒輪改質押維持率的提醒線
 * 是底部分頁（或「更多」）的第一頁，不顯示返回箭頭。右上角月曆圖示進每月資產月報（2026-12-19）。
 */
@Composable
fun AssetScreen(onOpenMonthlyReport: () -> Unit = {}) {
    var tab by rememberSaveable { mutableStateOf(AssetTab.TOTAL) }
    var addingDebt by remember { mutableStateOf(false) }
    var editingThresholds by remember { mutableStateOf(false) }

    HedgeScaffold(
        title = "資產",
        onBack = null,
        actions = {
            // 2026-12-19：每月資產月報
            IconButton(onClick = onOpenMonthlyReport) {
                Icon(Icons.Default.CalendarMonth, contentDescription = "每月資產月報")
            }
            if (tab == AssetTab.DEBT) {
                IconButton(onClick = { editingThresholds = true }) {
                    Icon(Icons.Default.Settings, contentDescription = "質押維持率提醒")
                }
            }
        },
        floatingActionButton = {
            if (tab == AssetTab.DEBT) {
                FloatingActionButton(onClick = { addingDebt = true }) {
                    Icon(Icons.Default.Add, contentDescription = "新增質押或貸款")
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            HedgeTabSwitcher(
                labels = AssetTab.entries.map { it.label },
                selectedIndex = tab.ordinal,
                onSelect = { tab = AssetTab.entries[it] },
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)
            )
            Box(modifier = Modifier.weight(1f)) {
                when (tab) {
                    AssetTab.TOTAL -> TotalAssetContent(
                        padding = PaddingValues(0.dp),
                        onManageDebts = { tab = AssetTab.DEBT }
                    )
                    AssetTab.DEBT -> DebtsContent(
                        padding = PaddingValues(0.dp),
                        adding = addingDebt,
                        onAddingChange = { addingDebt = it },
                        editingThresholds = editingThresholds,
                        onEditingThresholdsChange = { editingThresholds = it }
                    )
                }
            }
        }
    }
}
