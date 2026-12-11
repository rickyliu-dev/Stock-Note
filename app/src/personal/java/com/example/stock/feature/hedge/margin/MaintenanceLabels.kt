package com.example.stock.feature.hedge.margin

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.Maintenance
import com.example.stock.core.domain.hedge.model.MaintenanceAction

// 維持率的顯示文字與顏色（週檢視頁）。這個檔只有函式，沒有類別。

/** 316.67% */
fun Maintenance.ratioText(): String = ratioPct?.let { "${it.toPlainString()}%" } ?: "—"

/**
 * 狀態文字（卡 54，資金規則 v1.0），帶上目前規則的門檻數字：
 * 必補（< 下限）／正常（下限～出金門檻）／可出金（≥ 出金門檻）。null = 原始保證金為 0，沒有部位。
 */
fun MaintenanceAction?.label(rules: HedgeRules): String = when (this) {
    null -> "沒有部位"
    is MaintenanceAction.TopUp -> "必補（< ${rules.maintenanceFloorPct}%）"
    MaintenanceAction.Hold -> "正常（${rules.maintenanceFloorPct}%～${rules.withdrawTriggerPct}%）"
    is MaintenanceAction.Withdraw -> "可出金（≥ ${rules.withdrawTriggerPct}%）"
}

@Composable
fun MaintenanceAction?.color(): Color = when (this) {
    null -> Color.Unspecified
    is MaintenanceAction.TopUp -> MaterialTheme.colorScheme.error
    MaintenanceAction.Hold -> Color(0xFF2E7D32)
    is MaintenanceAction.Withdraw -> Color(0xFF1565C0)
}
