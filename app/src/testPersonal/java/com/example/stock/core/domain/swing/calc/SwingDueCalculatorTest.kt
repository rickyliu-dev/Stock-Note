package com.example.stock.core.domain.swing.calc

import com.example.stock.core.domain.swing.fake.SwingTestData
import com.example.stock.core.domain.swing.fake.SwingTestData.Q4
import com.example.stock.core.domain.swing.fake.SwingTestData.SWING_ID
import com.example.stock.core.domain.swing.model.SwingAccountOpening
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingSettlement
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 每個波段帳戶各自該結算哪幾季（2026-12-30）；舊帳戶在 2026 Q3 結算過 */
class SwingDueCalculatorTest {

    private val newId = 9L
    private val settled = listOf(SwingTestData.q3Settlement)
    private val firstQuarter = SwingQuarter(2027, 1)

    private fun due(opened: LocalDate?, today: LocalDate, settlements: List<SwingSettlement> = settled) =
        SwingDueCalculator.dueQuarters(newId, settlements, opened?.let { SwingAccountOpening(it, 0L) }, today)

    @Test
    fun `有結算過的帳戶接在自己的最後一季後面`() {
        assertEquals(listOf(Q4), SwingDueCalculator.dueQuarters(SWING_ID, settled, null, LocalDate(2027, 1, 5)))
    }

    @Test
    fun `一月開的新帳戶 四月才問第一季 不問開戶前的季`() {
        val opened = LocalDate(2027, 1, 4)

        assertEquals(emptyList<SwingQuarter>(), due(opened, LocalDate(2027, 1, 5)))
        assertEquals(emptyList<SwingQuarter>(), due(opened, LocalDate(2027, 3, 31)))
        assertEquals(listOf(firstQuarter), due(opened, LocalDate(2027, 4, 1)))
        assertEquals(listOf(firstQuarter, SwingQuarter(2027, 2)), due(opened, LocalDate(2027, 7, 1)))
    }

    @Test
    fun `年底開的新帳戶從第四季問起`() {
        assertEquals(listOf(Q4), due(LocalDate(2026, 12, 31), LocalDate(2027, 1, 5)))
    }

    @Test
    fun `開始用季結算以前就有的帳戶 不自動問好幾年`() {
        assertEquals(emptyList<SwingQuarter>(), due(LocalDate(2025, 2, 1), LocalDate(2027, 4, 1)))
    }

    @Test
    fun `從來沒結算過時 只有上一季才開始的帳戶會問`() {
        assertEquals(listOf(firstQuarter), due(LocalDate(2027, 1, 4), LocalDate(2027, 4, 1), emptyList()))
        assertEquals(emptyList<SwingQuarter>(), due(LocalDate(2026, 12, 1), LocalDate(2027, 4, 1), emptyList()))
    }

    @Test
    fun `還沒有交易的帳戶不問`() {
        assertEquals(emptyList<SwingQuarter>(), due(null, LocalDate(2027, 4, 1)))
    }
}
