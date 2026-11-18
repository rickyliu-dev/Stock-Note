package com.example.stock.feature.hedge.margin

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.Maintenance
import com.example.stock.core.domain.hedge.model.MaintenanceStatus

// 維持率的顯示文字與顏色，週檢視頁與維持率紀錄頁共用。這個檔只有函式，沒有類別。

/** 316.67% */
fun Maintenance.ratioText(): String = ratioPct?.let { "${it.toPlainString()}%" } ?: "—"

/** 狀態文字，帶上目前規則的門檻數字 */
fun MaintenanceStatus.label(rules: HedgeRules): String = when (this) {
    MaintenanceStatus.NO_POSITION -> "沒有部位"
    MaintenanceStatus.MUST_TOP_UP -> "必補（低於 ${rules.maintenanceFloorPct}%）"
    MaintenanceStatus.BELOW_BASE -> "低於基準（${rules.maintenanceBasePct}%）"
    MaintenanceStatus.OK -> "正常"
}

@Composable
fun MaintenanceStatus.color(): Color = when (this) {
    MaintenanceStatus.MUST_TOP_UP -> MaterialTheme.colorScheme.error
    MaintenanceStatus.BELOW_BASE -> Color(0xFFF57C00)
    MaintenanceStatus.OK -> Color(0xFF2E7D32)
    MaintenanceStatus.NO_POSITION -> Color.Unspecified
}
