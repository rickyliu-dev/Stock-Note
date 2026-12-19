package com.example.stock.feature.hedge.overview

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import com.example.stock.core.ui.component.SelectChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.stock.core.domain.hedge.model.HedgeWithdrawPreset
import com.example.stock.core.domain.hedge.model.HedgeWithdrawPresetState
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeSectionCard

/**
 * 出金門檻預設組（2026-12-18）：一排按鈕，點一下就把維持率下限、基準、出金門檻換成那一組。
 * 例如跌多時切成「出金降回 200%」，多留現金搶反彈。
 * 只影響之後的計算（維持率狀態、可出金金額、補錢金額），已記錄的維持率和出金不會改。
 * 還沒有任何一組時（全新安裝）只提示去設定新增。
 */
@Composable
internal fun WithdrawPresetSection(
    state: HedgeWithdrawPresetState?,
    onSelect: (HedgeWithdrawPreset) -> Unit,
    onOpenDecisions: () -> Unit = {}
) {
    if (state == null) return
    HedgeSectionCard(title = "出金門檻預設組") {
        if (state.presets.isEmpty()) {
            HedgeHint("還沒有預設組。到右上齒輪 →「規則參數」的維持率把現在的數字存成一組，之後就能在這裡一鍵切換。")
            return@HedgeSectionCard
        }
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.presets.forEach { preset ->
                SelectChip(
                    selected = preset.id == state.selectedId,
                    onClick = { onSelect(preset) },
                    label = { Text(preset.name) }
                )
            }
        }
        val rules = state.rules
        val current = "目前維持率 ≥ ${rules.withdrawTriggerPct}% 出金降回 ${rules.maintenanceBasePct}%，" +
            "低於 ${rules.maintenanceFloorPct}% 要補"
        HedgeHint(
            if (state.selectedId == null) "$current，不屬於任何一組。" else "$current。切換只影響之後的計算，已記錄的不會改。"
        )
        // 2026-12-19：切換時記的原因
        TextButton(onClick = onOpenDecisions) { Text("看決策紀錄") }
        if (state.presets.size == 1) {
            HedgeHint("到右上齒輪 →「規則參數」的維持率可以新增其他組。")
        }
    }
}
