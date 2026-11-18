package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.HedgeInputException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HedgeWeightParserTest {

    private fun assertRejected(text: String) {
        assertTrue(
            "「$text」應該被拒絕",
            runCatching { HedgeWeightParser.parse(text) }.exceptionOrNull() is HedgeInputException
        )
    }

    @Test
    fun `輸入 0_9 存成 90`() {
        assertEquals(90L, HedgeWeightParser.parse("0.9"))
    }

    @Test
    fun `輸入 2 存成 200`() {
        assertEquals(200L, HedgeWeightParser.parse("2"))
    }

    @Test
    fun `上下限 0_01 與 9_99 都可以`() {
        assertEquals(1L, HedgeWeightParser.parse("0.01"))
        assertEquals(999L, HedgeWeightParser.parse("9.99"))
    }

    @Test
    fun `0 與 10 超出範圍被拒絕`() {
        assertRejected("0")
        assertRejected("10")
    }

    @Test
    fun `超過兩位小數被拒絕`() {
        assertRejected("0.905")
    }

    @Test
    fun `不是數字或負數被拒絕`() {
        assertRejected("")
        assertRejected("abc")
        assertRejected("-1")
    }

    @Test
    fun `價格文字轉成乘 100 的整數不經過 Double`() {
        assertEquals(10_250L, Times100Parser.parse("102.5"))
        assertEquals(11_760L, Times100Parser.parse("117.60"))
        assertEquals(4_470_000L, Times100Parser.parse("44,700"))
        assertNull(Times100Parser.parse("102.505"))
    }
}
