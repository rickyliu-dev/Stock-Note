package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.OptionSpreadType
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 卡 57（2026-12-18）：平倉對話框兩腳損益加總後，照舊存成一個淨已實現損益 */
class OptionSpreadInputTest {

    private val input = OptionSpreadInput(
        id = 7L,
        openDate = LocalDate(2026, 12, 15),
        type = OptionSpreadType.CALL,
        sellStrikeText = "39100",
        buyStrikeText = "39200",
        setsText = "1",
        premiumText = "39",
        closed = true,
        closeDate = LocalDate(2026, 12, 18),
        sellPnlText = "1,950",
        buyPnlText = "-600",
        note = ""
    )

    @Test
    fun `已平倉 賣方加買方存成淨已實現損益`() {
        val spread = input.toSpread()

        assertEquals(1_350L, spread.realizedPnl)
        assertEquals(LocalDate(2026, 12, 18), spread.closeDate)
    }

    @Test
    fun `Put 一樣用賣方 買方兩格`() {
        val spread = input.copy(
            type = OptionSpreadType.PUT,
            sellStrikeText = "38000",
            buyStrikeText = "37900",
            sellPnlText = "-4,000",
            buyPnlText = "2,500"
        ).toSpread()

        assertEquals(-1_500L, spread.realizedPnl)
    }

    @Test
    fun `未平倉 不看兩格`() {
        val spread = input.copy(closed = false, sellPnlText = "", buyPnlText = "").toSpread()

        assertNull(spread.closeDate)
        assertNull(spread.realizedPnl)
    }
}
