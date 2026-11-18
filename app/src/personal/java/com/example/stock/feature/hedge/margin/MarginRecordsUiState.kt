package com.example.stock.feature.hedge.margin

import com.example.stock.core.domain.hedge.model.HedgeRules
import kotlinx.datetime.LocalDate

/**
 * 維持率紀錄頁的狀態。
 *
 * @param defaultOriginalMarginTotal 新增時預設帶入的原始保證金合計；null 代表不帶入
 * @param hasOpenPositions 有沒有未平倉部位（用來決定「不帶入」時要不要提示去契約設定）
 * @param rules 目前的規則（狀態文字要顯示 200% / 300% 這些門檻）
 */
data class MarginRecordsUiState(
    val isLoading: Boolean = true,
    val items: List<MarginRecordItem> = emptyList(),
    val defaultOriginalMarginTotal: Long? = null,
    val hasOpenPositions: Boolean = false,
    val rules: HedgeRules = HedgeRules.DEFAULT,
    val today: LocalDate
)
