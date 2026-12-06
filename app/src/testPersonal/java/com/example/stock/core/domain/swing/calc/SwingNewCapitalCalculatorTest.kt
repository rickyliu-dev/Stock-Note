package com.example.stock.core.domain.swing.calc

import com.example.stock.core.domain.swing.model.SwingCashFlow
import com.example.stock.core.domain.swing.model.SwingCashFlowType
import com.example.stock.core.domain.swing.model.SwingQuarter
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class SwingNewCapitalCalculatorTest {

    private val q4 = SwingQuarter(2026, 4)

    private fun flow(id: Long, date: LocalDate, type: SwingCashFlowType, amount: Long) =
        SwingCashFlow(transactionId = id, date = date, type = type, amount = amount)

    @Test
    fun `當季入金減出金`() {
        val flows = listOf(
            flow(1, LocalDate(2026, 10, 1), SwingCashFlowType.DEPOSIT, 50_000L),
            flow(2, LocalDate(2026, 11, 15), SwingCashFlowType.WITHDRAW, 227_090L),
            flow(3, LocalDate(2026, 12, 31), SwingCashFlowType.DEPOSIT, 1_000L)
        )

        assertEquals(-176_090L, SwingNewCapitalCalculator.newCapital(flows, emptySet(), q4))
    }

    @Test
    fun `其他季的現金流不算`() {
        val flows = listOf(
            flow(1, LocalDate(2026, 9, 30), SwingCashFlowType.DEPOSIT, 10_000L),
            flow(2, LocalDate(2027, 1, 1), SwingCashFlowType.WITHDRAW, 5_000L),
            flow(3, LocalDate(2026, 10, 2), SwingCashFlowType.DEPOSIT, 800L)
        )

        assertEquals(800L, SwingNewCapitalCalculator.newCapital(flows, emptySet(), q4))
    }

    @Test
    fun `標記成分紅提領的出金不算 未標記的出金照算`() {
        val flows = listOf(
            // Q3 的分紅在 Q4 提領
            flow(10, LocalDate(2026, 10, 3), SwingCashFlowType.WITHDRAW, 724L),
            flow(11, LocalDate(2026, 10, 3), SwingCashFlowType.WITHDRAW, 400L)
        )

        assertEquals(-400L, SwingNewCapitalCalculator.newCapital(flows, setOf(10L), q4))
    }
}
