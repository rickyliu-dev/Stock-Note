package com.example.stock.core.domain.hedge.model

/**
 * 收租的資金分配（卡 57，追蹤表「資金分配」頁），由 OptionIncomeAllocationCalculator 算。
 *
 * 價差虧損要從分配扣（2026-12-14 決定，和追蹤表一樣）：漲過 SC 時從 00685L 賣現貨取利，
 * 取利金額要大於 OP 損失，「取利實收 − OP 損失」和收租收入合起來才拿去 50/50。
 *
 * @param takeProfit 取利實收合計（元）
 * @param lossTotal 價差虧損合計（元，≤ 0）：淨已實現損益為負的合計
 * @param rentIncome 收租收入（元）：淨已實現損益為正的合計
 * @param base 可分配基數 = 取利實收 ＋ 價差虧損 ＋ 收租收入；可能是負數（取利還沒補足虧損）
 * @param uncoveredLoss 還沒用取利補足的虧損（元，≥ 0）= max(0, −(取利實收 ＋ 價差虧損))
 * @param withdrawn 累計提領
 * @param replenished 累計回補
 * @param available 可動用額度 = 基數 − 累計提領 − 累計回補
 * @param withdrawOwed 應提領欠額 = max(0, 基數) × 提領比例 − 累計提領；負數代表提領超過
 * @param replenishOwed 應回補欠額 = max(0, 基數) ×（1 − 提領比例）− 累計回補
 */
data class OptionIncomeAllocation(
    val takeProfit: Long,
    val lossTotal: Long,
    val rentIncome: Long,
    val base: Long,
    val uncoveredLoss: Long,
    val withdrawn: Long,
    val replenished: Long,
    val available: Long,
    val withdrawOwed: Long,
    val replenishOwed: Long
)
