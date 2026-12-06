package com.example.stock.core.domain.swing.calc

import com.example.stock.core.domain.swing.model.SwingCarryOver
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingSettlementInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** 預期值來自試算表「波段收益分配」2026 Q3（docs/任務卡 卡 41 的標準答案） */
class SwingSettlementCalculatorTest {

    private val q3 = SwingSettlementInput(
        startBase = 590_000L,
        newCapital = -169_306L,
        carriedDebt = 0L,
        endCash = 905L,
        endHoldings = 436_940L,
        withdrawn = 724L,
        profitShareBp = 5_000L,
        cashCapBp = 8_000L
    )

    @Test
    fun `2026 Q3 與試算表一致`() {
        val result = SwingSettlementCalculator.calculate(q3)

        assertEquals(420_694L, result.costLine)
        assertEquals(437_845L, result.settlementBase)
        assertEquals(17_151L, result.excessProfit)
        assertEquals(8_576L, result.entitledDividend)
        assertEquals(724L, result.withdrawable)
        assertEquals(437_121L, result.retained)
        assertEquals(7_852L, result.remainingDebt)
    }

    @Test
    fun `2026 Q3 接續到 Q4 的 B 與 E`() {
        val carry = SwingSettlementCalculator.carryOver(SwingSettlementCalculator.calculate(q3))

        assertEquals(SwingCarryOver(startBase = 437_121L, carriedDebt = 7_852L), carry)
    }

    @Test
    fun `Q4 帶入上季欠帳 現金夠時可提領等於應分配`() {
        val q4 = q3.copy(
            startBase = 437_121L, newCapital = -174_890L, carriedDebt = 7_852L,
            endCash = 100_000L, endHoldings = 200_000L, withdrawn = 0L
        )

        val result = SwingSettlementCalculator.calculate(q4)

        // D = 262,231、H = 300,000、I = 37,769、J = 18,884.5 → 18,885 + 7,852
        assertEquals(262_231L, result.costLine)
        assertEquals(37_769L, result.excessProfit)
        assertEquals(26_737L, result.entitledDividend)
        assertEquals(26_737L, result.withdrawable)
    }

    @Test
    fun `虧損季沒有溢出利潤 下季起點直接用季末基底`() {
        val loss = q3.copy(endCash = 10_000L, endHoldings = 380_000L, withdrawn = 0L, carriedDebt = 500L)

        val result = SwingSettlementCalculator.calculate(loss)

        assertEquals(0L, result.excessProfit)
        // 只剩上季欠帳
        assertEquals(500L, result.entitledDividend)
        assertEquals(390_000L, SwingSettlementCalculator.carryOver(result).startBase)
    }

    @Test
    fun `實際提領比可提領少 留存與欠帳都用實際提領計算`() {
        val result = SwingSettlementCalculator.calculate(q3.copy(withdrawn = 500L))

        assertEquals(724L, result.withdrawable)
        assertEquals(437_345L, result.retained)
        assertEquals(8_076L, result.remainingDebt)
    }

    @Test
    fun `季末現金很少時可提領被現金上限卡住並無條件捨去`() {
        // floor(905 × 80%) = floor(724.0) = 724；改成 903 → floor(722.4) = 722
        val result = SwingSettlementCalculator.calculate(q3.copy(endCash = 903L, endHoldings = 436_942L))

        assertEquals(722L, result.withdrawable)
    }

    @Test
    fun `季末現金是負的時可提領為 0`() {
        val result = SwingSettlementCalculator.calculate(q3.copy(endCash = -100L, endHoldings = 437_945L))

        assertEquals(0L, result.withdrawable)
    }

    @Test
    fun `提領金額可以是 0 到可提領之間`() {
        SwingSettlementCalculator.validateWithdrawn(0L, 724L)
        SwingSettlementCalculator.validateWithdrawn(724L, 724L)
    }

    @Test
    fun `提領金額超過可提領或是負數時丟出錯誤`() {
        assertThrows(SwingInputException::class.java) { SwingSettlementCalculator.validateWithdrawn(725L, 724L) }
        assertThrows(SwingInputException::class.java) { SwingSettlementCalculator.validateWithdrawn(-1L, 724L) }
    }
}
