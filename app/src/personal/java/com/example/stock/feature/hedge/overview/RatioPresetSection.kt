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
import com.example.stock.core.domain.hedge.model.HedgeRatioPreset
import com.example.stock.core.domain.hedge.model.HedgeRatioPresetState
import com.example.stock.feature.hedge.common.HedgeFormat
import com.example.stock.feature.hedge.common.HedgeHint
import com.example.stock.feature.hedge.common.HedgeSectionCard

/**
 * 空單比例預設組（2026-12-17）：一排按鈕，點一下就把區間下限、目標、區間上限換成那一組。
 * 只影響之後的計算（避險比例、建議口數），已記錄的再平衡和快照不會改。
 * 還沒有任何一組時（全新安裝）只提示去設定新增。
 */
@Composable
internal fun RatioPresetSection(
    state: HedgeRatioPresetState?,
    onSelect: (HedgeRatioPreset) -> Unit,
    onOpenDecisions: () -> Unit = {}
) {
    if (state == null) return
    HedgeSectionCard(title = "空單比例預設組") {
        if (state.presets.isEmpty()) {
            HedgeHint("還沒有預設組。到右上齒輪 →「規則參數」把現在的比例存成一組，之後就能在這裡一鍵切換。")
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
        val current = "目前 ${HedgeFormat.bp(rules.lowerBandBp)}–${HedgeFormat.bp(rules.upperBandBp)}" +
            "（目標 ${HedgeFormat.bp(rules.targetBp)}）"
        HedgeHint(
            if (state.selectedId == null) "$current，不屬於任何一組。" else "$current。切換只影響之後的建議，已記錄的不會改。"
        )
        // 2026-12-19：切換時記的原因
        TextButton(onClick = onOpenDecisions) { Text("看決策紀錄") }
        if (state.presets.size == 1) {
            HedgeHint("到右上齒輪 →「規則參數」可以新增其他組。")
        }
    }
}
