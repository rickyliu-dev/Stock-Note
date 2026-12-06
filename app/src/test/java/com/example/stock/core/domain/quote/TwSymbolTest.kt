package com.example.stock.core.domain.quote

import org.junit.Assert.assertEquals
import org.junit.Test

class TwSymbolTest {

    @Test
    fun `台股代號去掉上市上櫃後綴`() {
        assertEquals("0050", TwSymbol.normalize("0050.TW"))
        assertEquals("6488", TwSymbol.normalize("6488.TWO"))
        assertEquals("00685L", TwSymbol.normalize("00685L.TW"))
        assertEquals("0050", TwSymbol.normalize("0050"))
    }

    @Test
    fun `美股與加密貨幣代號不變`() {
        assertEquals("AAPL", TwSymbol.normalize("AAPL"))
        assertEquals("BTC-USD", TwSymbol.normalize("BTC-USD"))
        assertEquals("", TwSymbol.normalize(""))
    }
}
