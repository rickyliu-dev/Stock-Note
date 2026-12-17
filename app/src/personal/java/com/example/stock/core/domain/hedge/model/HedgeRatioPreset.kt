package com.example.stock.core.domain.hedge.model

/**
 * 空單比例預設組（2026-12-17，收件匣「避險設定預設組」）：區間下限、目標、區間上限三個比例存成一組，
 * 在避險頁一鍵切換。切換只影響之後的計算，已記錄的再平衡、快照不會改。
 *
 * 比例用 bp（0.01%）存成整數，和 [HedgeRules] 一樣。
 *
 * @param id 新增時用 0，資料庫自動產生
 * @param name 顯示在按鈕上的名稱，例如「平常」「跌多」
 */
data class HedgeRatioPreset(
    val id: Long = 0L,
    val name: String,
    val lowerBandBp: Long,
    val targetBp: Long,
    val upperBandBp: Long
) {
    /** 三個比例和目前規則完全相同 */
    fun matches(rules: HedgeRules): Boolean =
        lowerBandBp == rules.lowerBandBp && targetBp == rules.targetBp && upperBandBp == rules.upperBandBp

    companion object {
        /** 名稱最多幾個字（按鈕要放得下） */
        const val NAME_MAX_LENGTH = 10
    }
}

/**
 * 避險頁和設定頁看到的預設組清單。
 *
 * @param selectedId 目前選中的那一組；沒有選、或選的那組已刪掉時是 null
 */
data class HedgeRatioPresetState(
    val presets: List<HedgeRatioPreset> = emptyList(),
    val selectedId: Long? = null,
    val rules: HedgeRules = HedgeRules.DEFAULT
)
