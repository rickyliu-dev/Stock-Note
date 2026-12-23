package com.example.stock.feature.hedge.alert

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeLabelValue
import com.example.stock.feature.hedge.common.HedgeScaffold
import com.example.stock.feature.hedge.common.HedgeSectionCard
import java.math.RoundingMode
import java.util.Locale

/**
 * 維持率通知（2026-12-19）：從避險設定進來。打開開關時，Android 13 以上會先問通知權限。
 */
@Composable
fun MaintenanceAlertScreen(
    onBack: () -> Unit,
    viewModel: MaintenanceAlertViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // 等權限結果時要打開哪一個開關
    var pendingEnable by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            pendingEnable?.invoke(true)
        } else {
            viewModel.showMessage("沒有通知權限就收不到通知：到手機設定 → 應用程式 → Stock Pro → 通知 打開。")
        }
        pendingEnable = null
    }
    val turnOn: ((Boolean) -> Unit) -> Unit = { setter ->
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            pendingEnable = setter
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            setter(true)
        }
    }

    HedgeScaffold(title = "維持率通知", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            HedgeSectionCard(title = "期貨估算維持率") {
                AlertSwitchRow(
                    label = "跨線時通知",
                    checked = uiState.settings.hedgeEnabled,
                    onCheckedChange = { checked ->
                        if (checked) turnOn(viewModel::setHedgeEnabled) else viewModel.setHedgeEnabled(false)
                    }
                )
                HedgeLabelValue("低於這條通知（維持率下限）", "${uiState.lowPct}%")
                HedgeLabelValue("達到這條通知（出金門檻）", "${uiState.highPct}%")
                HedgeLabelValue(
                    "現在的估算維持率",
                    uiState.estimatedRatio?.let { "${it.setScale(1, RoundingMode.HALF_UP).toPlainString()}%" } ?: "算不出來"
                )
                HedgeHint("兩條線就是「規則參數」的維持率下限和出金門檻，切換出金門檻預設組也會跟著變。")
            }

            HedgeSectionCard(title = "質押維持率") {
                AlertSwitchRow(
                    label = "變差時通知",
                    checked = uiState.settings.pledgeEnabled,
                    onCheckedChange = { checked ->
                        if (checked) turnOn(viewModel::setPledgeEnabled) else viewModel.setPledgeEnabled(false)
                    }
                )
                HedgeLabelValue("低於這條通知「注意」", "${uiState.pledgeThresholds.watchPercent}%")
                HedgeLabelValue("低於這條通知「要先補錢」", "${uiState.pledgeThresholds.topUpPercent}%")
                if (uiState.pledges.isEmpty()) {
                    HedgeHint("還沒有填了股票和股數的質押，算不出維持率。")
                } else {
                    uiState.pledges.forEach { row ->
                        HedgeLabelValue(
                            row.label,
                            row.ratioPct?.let { String.format(Locale.US, "%.1f%%", it) } ?: "沒有報價"
                        )
                    }
                }
                HedgeHint("質押維持率 = 質押股數 × 現價 ÷ 借款；同一家公司要整合算還是單筆看，在資產頁「負債」選。兩條線在資產頁「負債」右上角的齒輪改；一般券商 130% 追繳，實際以券商為準。")
            }

            HedgeSectionCard(title = "什麼時候檢查") {
                HedgeHint("期貨交易時段（日盤、夜盤）每 30 分鐘在背景檢查一次：日盤會順便更新現貨報價，再抓期貨即時價。手機省電時系統可能延後。")
                HedgeHint("首頁按更新、或首頁盤中自動更新後也會檢查一次。")
                HedgeHint("跨線只通知一次；要回到線內 10 個百分點以上（例如下限 200%，回到 210%）才算回來，之後再跨線才會再通知。")
                HedgeHint("估算維持率只當參考，以期貨商的數字為準；沒有輸入過維持率紀錄時算不出來，也不會通知。")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = viewModel::checkNow) { Text("現在檢查一次") }
                    OutlinedButton(onClick = viewModel::sendTest) { Text("送測試通知") }
                }
                uiState.message?.let { HedgeHint(it) }
            }
        }
    }
}

@Composable
internal fun AlertSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
