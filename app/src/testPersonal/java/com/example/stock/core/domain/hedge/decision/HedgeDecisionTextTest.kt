package com.example.stock.core.domain.hedge.decision

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HedgeDecisionTextTest {

    @Test
    fun `維持率和避險比例換成整數`() {
        assertEquals(31667L, HedgeDecisionText.pctTimes100(BigDecimal("316.666")))
        assertEquals(1916L, HedgeDecisionText.ratioBp(BigDecimal("0.19158")))
        assertNull(HedgeDecisionText.pctTimes100(null))
        assertNull(HedgeDecisionText.ratioBp(null))
    }

    @Test
    fun `顯示文字`() {
        assertEquals("316.67%", HedgeDecisionText.pctTimes100Text(31667L))
        assertEquals("300%", HedgeDecisionText.pctTimes100Text(30000L))
        assertEquals("19.16%", HedgeDecisionText.bp(1916L))
        assertEquals("30%", HedgeDecisionText.bp(3000L))
        assertEquals("0%", HedgeDecisionText.bp(0L))
    }

    @Test
    fun `原因整理成一行`() {
        assertEquals("a b", HedgeDecisionText.normalizeReason(" a \r\n\n b "))
        assertEquals("", HedgeDecisionText.normalizeReason("   "))
    }
}
