package com.example.stock.core.data.hedge

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 證交所 MIS 加權指數（tse_t00.tw）的解析 */
class TaiexIndexParserTest {

    @Test
    fun `有最新指數 用 z`() {
        val parsed = TaiexIndexParser.parse(
            """{"msgArray":[{"z":"27850.12","y":"27700.00","d":"20261215","t":"13:30:00"}],"rtcode":"0000"}"""
        )
        assertEquals(0, BigDecimal("27850.12").compareTo(parsed.value))
        assertEquals("12/15 13:30", parsed.quoteTime)
        assertFalse(parsed.isPreviousClose)
    }

    @Test
    fun `還沒開盤 z 是減號 用昨收`() {
        val parsed = TaiexIndexParser.parse("""{"msgArray":[{"z":"-","y":"27700.00","d":"20261215","t":"08:30:00"}],"rtcode":"0000"}""")
        assertEquals(0, BigDecimal("27700").compareTo(parsed.value))
        assertTrue(parsed.isPreviousClose)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rtcode 不是 0000 丟錯`() {
        TaiexIndexParser.parse("""{"msgArray":[],"rtcode":"5000"}""")
    }
}
