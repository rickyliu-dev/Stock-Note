package com.example.stock.feature.asset.report

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.stock.core.domain.totalasset.report.MonthlyAssetReport
import com.example.stock.core.domain.totalasset.report.MonthlyReportText
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeScaffold
import kotlinx.coroutines.launch

private val UpColor = Color(0xFFE53935)
private val DownColor = Color(0xFF43A047)

/**
 * 每月資產月報（2026-12-19，只有 personal）：每個月一張卡，新的在上面。
 * 淨值、資產、負債的變化，扣掉出入金後真正賺賠多少，和這個月的收租、取利。
 * 數字用整體資產頁同一份每日紀錄和同一個帳戶選擇。
 * 最上面是月初通知的開關；Android 13 以上要允許通知才推得出來。
 */
@Composable
fun MonthlyReportScreen(
    onBack: () -> Unit,
    viewModel: MonthlyReportViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // 從設定頁回來、權限對話框結束後重讀權限
    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) { viewModel.refreshPermission() }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        viewModel.refreshPermission()
    }
    val allowNotifications: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            // 舊版 Android 沒有權限對話框：打開這個 App 的通知設定
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            )
        }
    }

    HedgeScaffold(title = "每月資產月報", onBack = onBack, snackbarHostState = snackbarHostState) { padding ->
        if (!uiState.isLoaded) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@HedgeScaffold
        }
        val listState = rememberLazyListState()
        // 從通知點進來：捲到那個月（第 0 列是通知設定）
        LaunchedEffect(uiState.highlightMonth, uiState.reports.size) {
            val index = uiState.reports.indexOfFirst { it.month == uiState.highlightMonth }
            if (index >= 0) listState.scrollToItem(index + 1)
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "settings") {
                NotifySettingsCard(
                    enabled = uiState.notifyEnabled,
                    canNotify = uiState.canNotify,
                    hasReport = uiState.reports.isNotEmpty(),
                    onEnabledChange = viewModel::setNotifyEnabled,
                    onAllow = allowNotifications,
                    onTest = {
                        val sent = viewModel.sendTest()
                        if (!sent) scope.launch { snackbarHostState.showSnackbar("送不出去：還沒有月報或沒有通知權限") }
                    }
                )
            }
            if (uiState.reports.isEmpty()) {
                item(key = "empty") {
                    HedgeHint("還沒有月報。打開資產頁的整體資產或首頁更新報價時會存當天一筆，有紀錄的月份就會出現在這裡；在整體資產手動補的也算。")
                }
            }
            items(uiState.reports, key = { it.month.toString() }) { report ->
                MonthCard(report = report, highlighted = report.month == uiState.highlightMonth)
            }
        }
    }
}

@Composable
private fun NotifySettingsCard(
    enabled: Boolean,
    canNotify: Boolean,
    hasReport: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    onAllow: () -> Unit,
    onTest: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("月初通知", style = MaterialTheme.typography.titleSmall)
                    HedgeHint("每月 1 號以後推上個月的月報；那天沒開 App 的話，下次打開時推。")
                }
                Switch(checked = enabled, onCheckedChange = onEnabledChange)
            }
            if (enabled && !canNotify) {
                HedgeHint("還沒有允許通知，月報推不出來。", isError = true)
                TextButton(onClick = onAllow) { Text("允許通知") }
            }
            if (enabled && canNotify && hasReport) {
                TextButton(onClick = onTest) { Text("送一則測試通知") }
            }
        }
    }
}

@Composable
private fun MonthCard(report: MonthlyAssetReport, highlighted: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        border = if (highlighted) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${report.month.year} 年 ${report.month.month} 月",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (!report.isComplete) {
                    Text("進行中", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                }
            }
            HedgeHint(periodText(report))

            HedgeLabelValue(
                label = "淨值",
                value = "${MonthlyReportText.money(report.start.net)} → ${MonthlyReportText.money(report.end.net)}"
            )
            HedgeLabelValue(
                label = "淨值變化",
                value = changeText(report.netChange, report.netChangePercent),
                valueColor = changeColor(report.netChange),
                emphasized = true
            )
            if (report.hasFlowAdjustment) {
                if (report.netFlow != 0L) {
                    HedgeLabelValue(label = "出入金", value = MonthlyReportText.signed(report.netFlow))
                }
                HedgeLabelValue(
                    label = "扣掉出入金",
                    value = changeText(report.netChangeExcludingFlows, report.netChangeExcludingFlowsPercent),
                    valueColor = changeColor(report.netChangeExcludingFlows)
                )
                if (report.debtChange != 0L) HedgeHint("借錢、還款也當出入金扣掉，不算賺賠。")
            }
            if (report.includesManual) {
                HedgeHint("有用到手動補的紀錄，碰到它的那段沒有扣出入金。")
            }

            if (report.otherAssetsRemoved != 0L) {
                HedgeHint("這個月刪掉的其他資產 ${MonthlyReportText.money(report.otherAssetsRemoved)} 不算虧損，已經從變化裡排除。")
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            HedgeLabelValue(label = "資產合計", value = MonthlyReportText.signed(report.assetChange), valueColor = changeColor(report.assetChange))
            if (report.hasBreakdown) {
                HedgeLabelValue(label = "　股票現值", value = MonthlyReportText.signed(report.stockChange))
                HedgeLabelValue(label = "　現金", value = MonthlyReportText.signed(report.cashChange))
                HedgeLabelValue(label = "　期貨權益", value = MonthlyReportText.signed(report.futuresChange))
                if (report.hasOtherAssets) {
                    HedgeLabelValue(label = "　其他資產", value = MonthlyReportText.signed(report.otherAssetsChange))
                }
            } else {
                HedgeHint("起點或終點是手動補的紀錄，只有合計，不分股票、現金、期貨、其他資產。")
            }
            HedgeLabelValue(
                label = "負債",
                value = "${MonthlyReportText.money(report.start.debt ?: 0L)} → ${MonthlyReportText.money(report.end.debt ?: 0L)}" +
                    "（${MonthlyReportText.signed(report.debtChange)}）"
            )

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            if (report.hasOptionActivity) {
                if (report.optionClosedCount > 0) {
                    HedgeLabelValue(
                        label = "收租已實現（${report.optionClosedCount} 筆平倉）",
                        value = MonthlyReportText.signed(report.optionRealizedPnl),
                        valueColor = changeColor(report.optionRealizedPnl)
                    )
                }
                if (report.takeProfitCount > 0) {
                    HedgeLabelValue(
                        label = "取利實收（${report.takeProfitCount} 筆）",
                        value = MonthlyReportText.signed(report.takeProfitAmount)
                    )
                }
            } else {
                HedgeHint("這個月沒有收租平倉或取利。")
            }
            if (report.missingFuturesEquity) {
                HedgeHint("有一天沒有期貨權益數（當 0 算），期貨權益的變化可能不準。到避險頁輸入一次權益總值就有了。")
            }
        }
    }
}

private fun periodText(report: MonthlyAssetReport): String {
    val start = report.start.date
    val end = report.end.date
    val from = if (report.startsMidMonth) "從 ${start.monthNumber}/${start.dayOfMonth} 第一筆紀錄起" else "上月底（${start.monthNumber}/${start.dayOfMonth}）起"
    val to = if (report.isComplete) "到 ${end.monthNumber}/${end.dayOfMonth}" else "到 ${end.monthNumber}/${end.dayOfMonth}（這個月還沒過完）"
    return "$from，$to"
}

private fun changeText(change: Long, percent: Double?): String =
    MonthlyReportText.signed(change) + (percent?.let { "（${MonthlyReportText.signedPercent(it)}）" } ?: "")

private fun changeColor(change: Long): Color = when {
    change > 0L -> UpColor
    change < 0L -> DownColor
    else -> Color.Unspecified
}
