package com.example.stock.core.domain.hedge.model

/**
 * 維持率的參考動作（卡 54，資金規則 v1.0；架構 6.7）。只給參考數字，做不做由使用者決定。金額單位都是元。
 * 門檻都從 [HedgeRules] 讀：下限 maintenanceFloorPct、基準 maintenanceBasePct、出金門檻 withdrawTriggerPct。
 */
sealed class MaintenanceAction {

    /** 維持率 ≥ 出金門檻：出金 [amount] 降回基準，錢回現金帳戶 */
    data class Withdraw(val amount: Long) : MaintenanceAction()

    /** 下限 ≤ 維持率 < 出金門檻：不動 */
    data object Hold : MaintenanceAction()

    /**
     * 維持率 < 下限：補回基準。
     *
     * @param required 需要轉入 = 原始保證金 × 基準% − 權益
     * @param fromCash 從現金帳戶轉入 = min(需要, 現金合計)
     * @param toSell 現金不夠、要賣 sellSymbol 的金額 = 需要 − 從現金
     * @param sellCap 單次賣出上限 = sellSymbol 持股市值 × 賣出上限比例
     * @param overCap 超過單次賣出上限的部分 = max(0, 要賣 − 上限)；只提示，不替使用者決定
     */
    data class TopUp(
        val required: Long,
        val fromCash: Long,
        val toSell: Long,
        val sellCap: Long,
        val overCap: Long
    ) : MaintenanceAction()
}
