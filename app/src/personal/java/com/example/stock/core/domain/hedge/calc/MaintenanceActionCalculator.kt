package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.MaintenanceAction
import java.math.BigInteger

/**
 * 維持率參考動作（卡 54，資金規則 v1.0；架構 6.7）：
 * 維持率 ≥ 出金門檻 → 出金降回基準；< 下限 → 從現金帳戶補回基準，現金不夠才賣 sellSymbol；其他不動。
 *
 * 不改 [MaintenanceEvaluator]（10.5 的狀態與可出金金額照舊）。門檻判斷用整數乘法比較，金額捨去到元。
 */
object MaintenanceActionCalculator {

    private val HUNDRED = BigInteger.valueOf(100L)

    /**
     * @param equity 期貨權益（最新維持率紀錄）
     * @param originalMarginTotal 原始保證金合計（最新維持率紀錄）
     * @param cashTotal 參與避險的現金帳戶現金合計
     * @param sellSymbolValue sellSymbol 持股市值（新台幣帳戶合計、不乘權重）
     * @return 原始保證金 ≤ 0（沒有部位）時 null
     */
    fun calculate(
        equity: Long,
        originalMarginTotal: Long,
        cashTotal: Long,
        sellSymbolValue: Long,
        rules: HedgeRules
    ): MaintenanceAction? {
        if (originalMarginTotal <= 0L) return null

        val scaledEquity = BigInteger.valueOf(equity).multiply(HUNDRED)
        val margin = BigInteger.valueOf(originalMarginTotal)
        val base = margin.multiply(BigInteger.valueOf(rules.maintenanceBasePct))
        val floor = margin.multiply(BigInteger.valueOf(rules.maintenanceFloorPct))
        val trigger = margin.multiply(BigInteger.valueOf(rules.withdrawTriggerPct))

        return when {
            scaledEquity >= trigger ->
                // (權益 × 100 − 原始保證金 × 基準%) ÷ 100，捨去到元
                MaintenanceAction.Withdraw(amount = scaledEquity.subtract(base).divide(HUNDRED).toLong())

            scaledEquity < floor -> {
                val required = base.subtract(scaledEquity).divide(HUNDRED).toLong()
                val fromCash = minOf(required, maxOf(0L, cashTotal))
                val toSell = required - fromCash
                val sellCap = HedgeFundingCalculator.sellCap(sellSymbolValue, rules.sellCapBp)
                MaintenanceAction.TopUp(
                    required = required,
                    fromCash = fromCash,
                    toSell = toSell,
                    sellCap = sellCap,
                    overCap = maxOf(0L, toSell - sellCap)
                )
            }

            else -> MaintenanceAction.Hold
        }
    }
}
