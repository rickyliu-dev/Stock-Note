package com.example.stock.core.domain.hedge.model

/**
 * 收租的資金分配（卡 57，追蹤表「資金分配」頁），由 OptionIncomeAllocationCalculator 算。
 *
 * 價差虧損和避險空單虧損一樣處理（2026-12-14 決定）：虧損已經在期貨權益數裡，
 * 由維持率「補回」與檢查點「賣現貨、先補期貨」補上，所以**不從**這裡的分配扣，只顯示。
 * 追蹤表的「取利實收」「配對虧損」因此不用。
 *
 * @param lossTotal 價差虧損合計（元，≤ 0）：淨已實現損益為負的合計，只顯示
 * @param rentIncome 收租收入（元）：淨已實現損益為正的合計
 * @param withdrawn 累計提領
 * @param replenished 累計回補
 * @param available 可動用額度 = 收租收入 − 累計提領 − 累計回補
 * @param withdrawOwed 應提領欠額 = 收租收入 × 提領比例 − 累計提領；負數代表提領超過
 * @param replenishOwed 應回補欠額 = 收租收入 ×（1 − 提領比例）− 累計回補
 */
data class OptionIncomeAllocation(
    val lossTotal: Long,
    val rentIncome: Long,
    val withdrawn: Long,
    val replenished: Long,
    val available: Long,
    val withdrawOwed: Long,
    val replenishOwed: Long
)
