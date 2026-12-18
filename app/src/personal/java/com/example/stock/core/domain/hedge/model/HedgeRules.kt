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
 * @param reserveRatioBp 備用金保留水位：淨空單名目 × 這個比例（輔助 A；卡 29 起停用，保留欄位）
 * @param sellCapBp 賣出補資金的上限：[sellSymbol] 持股市值 × 這個比例（輔助 A）
 * @param sellSymbol 資金不夠時可以賣出來補加空資金的標的（輔助 A）
 * @param optionThreeMaxBp 選擇 3（平倉鎖利）開放門檻：每口名目 ÷ 避險基礎 ≤ 這個比例才開放（輔助 B）
 * @param defaultBuySymbol 選擇 2（出金買現貨）預設帶入的買進標的（輔助 B）
 * @param reserveMultipleTimes100 備用金池目標值 T = 原始保證金合計 × 倍數，存 ×100（450 = 4.5 倍；卡 29；卡 53 起停用，保留欄位）
 * @param reserveTargetBp 備用金池目標值 T = 避險基礎 × 這個比例（3333 = 33.33%；卡 53）
 * @param withdrawTriggerPct 維持率達到這個百分比就出金降回基準（卡 54）
 * @param resetSellBelowTargetBp 上漲重置時總池未達 T：賣出增加金額的這個比例（卡 55）
 * @param resetSellAtTargetBp 上漲重置時總池已達 T：賣出增加金額的這個比例（卡 55）
 * @param shortProfitRewardPct 空單取利出金分給獎勵帳戶的百分比 X（0–100，說明書 v0.11）
 * @param selectedRatioPresetId 目前選中的空單比例預設組（2026-12-17）；null 代表沒有選。
 *   上面三個比例（區間下限、目標、區間上限）仍是計算用的值，切換預設組時會把那一組的三個比例複製過來。
 * @param selectedWithdrawPresetId 目前選中的出金門檻預設組（2026-12-18）；null 代表沒有選。
 *   維持率下限、基準、出金門檻仍是計算用的值，切換預設組時會把那一組的三個數字複製過來。
 */
data class HedgeRules(
    val lowerBandBp: Long = 2500L,
    val upperBandBp: Long = 3500L,
    val targetBp: Long = 3000L,
    val rebalanceTriggerBp: Long = 1000L,
    val maintenanceFloorPct: Long = 200L,
    val maintenanceBasePct: Long = 300L,
    val defaultContractCode: String = "SRF",
    val reserveRatioBp: Long = 1000L,
    val sellCapBp: Long = 2000L,
    val sellSymbol: String = "00685L",
    val optionThreeMaxBp: Long = 500L,
    val defaultBuySymbol: String = "0050",
    val reserveMultipleTimes100: Long = 450L,
    val reserveTargetBp: Long = 3333L,
    val withdrawTriggerPct: Long = 400L,
    val resetSellBelowTargetBp: Long = 5000L,
    val resetSellAtTargetBp: Long = 3333L,
    val shortProfitRewardPct: Long = 10L,
    val selectedRatioPresetId: Long? = null,
    val selectedWithdrawPresetId: Long? = null
) {
    companion object {
        val DEFAULT = HedgeRules()
    }
}
