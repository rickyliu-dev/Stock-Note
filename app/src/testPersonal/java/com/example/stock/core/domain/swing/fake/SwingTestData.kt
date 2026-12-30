package com.example.stock.core.domain.swing.fake

import com.example.stock.core.domain.swing.calc.SwingAllocationCalculator
import com.example.stock.core.domain.swing.model.SwingAccount
import com.example.stock.core.domain.swing.model.SwingAllocationBucket
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingSettlement
import com.example.stock.core.domain.swing.model.SwingSettlementInput
import kotlinx.datetime.LocalDate

/** 試算表「波段收益分配」2026 Q3（卡 41 的標準答案） */
object SwingTestData {
    const val SWING_ID = 2L
    val Q3 = SwingQuarter(2026, 3)
    val Q4 = SwingQuarter(2026, 4)

    val swingAccount = SwingAccount(SWING_ID, "波段", "TWD", cashManagementEnabled = true)

    val q3Input = SwingSettlementInput(
        startBase = 590_000L,
        newCapital = -169_306L,
        carriedDebt = 0L,
        endCash = 905L,
        endHoldings = 436_940L,
        withdrawn = 724L,
        profitShareBp = 5_000L,
        cashCapBp = 8_000L
    )

    val q3Settlement = SwingSettlement(
        accountId = SWING_ID,
        quarter = Q3,
        input = q3Input,
        benchmarkStartPriceTimes100 = 10_935L,
        benchmarkEndPriceTimes100 = 11_240L,
        settledDate = LocalDate(2026, 12, 5),
        allocations = SwingAllocationCalculator.allocate(724L, SwingAllocationBucket.DEFAULTS).lines
    )
}
