package com.example.stock.core.domain.hedge.model

/**
 * 避險規則參數（避險功能架構 5.5）。數字不寫死在計算裡，全部從這裡帶入。
 *
 * 比例類用 bp（基點，0.01%）存成整數：2500 bp = 25%。
 *
 * @param lowerBandBp 區間下限，低於就加空
 * @param upperBandBp 區間上限，高於就減空
 * @param targetBp 調整時拉回這裡附近
 * @param rebalanceTriggerBp 加權市值較上次再平衡變動達到這個幅度算檢查點
 * @param maintenanceFloorPct 維持率低於這個百分比必補
 * @param maintenanceBasePct 維持率基準（300 = 3 倍原始保證金）
 * @param defaultContractCode 沒有任何空單時，建議口數用哪個契約算
 */
data class HedgeRules(
    val lowerBandBp: Long = 2500L,
    val upperBandBp: Long = 3500L,
    val targetBp: Long = 3000L,
    val rebalanceTriggerBp: Long = 1000L,
    val maintenanceFloorPct: Long = 200L,
    val maintenanceBasePct: Long = 300L,
    val defaultContractCode: String = "SRF"
) {
    companion object {
        val DEFAULT = HedgeRules()
    }
}
