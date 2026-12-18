package com.example.stock.core.domain.hedge.model

/**
 * 出金門檻預設組（2026-12-18，收件匣「避險設定預設組」第二組）：維持率下限、基準（出金降回到這裡）、
 * 出金門檻三個百分比存成一組，在避險頁一鍵切換。例如跌多時切成「出金降回 200%」，多留現金搶反彈。
 * 切換只影響之後的計算，已記錄的維持率、出金不會改。
 *
 * 三個數字一起存，是因為它們要一起符合「下限 < 基準 < 出金門檻」；只換其中一兩個，可能跟另外的對不上。
 * X% 獎勵比例不在這裡，維持規則參數裡單獨一個值（12/14 決定）。
 *
 * @param id 新增時用 0，資料庫自動產生
 * @param name 顯示在按鈕上的名稱，例如「平常」「跌多」
 * @param maintenanceFloorPct 低於必補（%）
 * @param maintenanceBasePct 基準：出金降回、補錢補回到這裡（%）
 * @param withdrawTriggerPct 達到就出金（%）
 */
data class HedgeWithdrawPreset(
    val id: Long = 0L,
    val name: String,
    val maintenanceFloorPct: Long,
    val maintenanceBasePct: Long,
    val withdrawTriggerPct: Long
) {
    /** 三個百分比和目前規則完全相同 */
    fun matches(rules: HedgeRules): Boolean =
        maintenanceFloorPct == rules.maintenanceFloorPct &&
            maintenanceBasePct == rules.maintenanceBasePct &&
            withdrawTriggerPct == rules.withdrawTriggerPct

    companion object {
        /** 名稱最多幾個字（按鈕要放得下），和空單比例預設組一樣 */
        const val NAME_MAX_LENGTH = HedgeRatioPreset.NAME_MAX_LENGTH
    }
}

/**
 * 避險頁和設定頁看到的出金門檻預設組清單。
 *
 * @param selectedId 目前選中的那一組；沒有選、或選的那組已刪掉時是 null
 */
data class HedgeWithdrawPresetState(
    val presets: List<HedgeWithdrawPreset> = emptyList(),
    val selectedId: Long? = null,
    val rules: HedgeRules = HedgeRules.DEFAULT
)
