package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.OptionEntry
import com.example.stock.core.domain.hedge.model.OptionExpiryKind
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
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
        premiumText = "",
        sellPremiumText = "120",
        buyPremiumText = "81",
        expiryKind = OptionExpiryKind.FRIDAY,
        feeText = "12",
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

    private fun assertRejected(input: OptionSpreadInput, reason: String) {
        val e = assertThrows(HedgeInputException::class.java) { input.toSpread() }
        assertEquals(reason, e.reason)
    }

    @Test
    fun `收到點數是賣方減買方 兩腳 種類和手續費一起存`() {
        val spread = input.copy(sellPremiumText = "40.5", buyPremiumText = "25").toSpread()

        assertEquals(1_550L, spread.premiumTimes100)
        assertEquals(OptionEntry(4_050L, 2_500L, OptionExpiryKind.FRIDAY, 12L), spread.entry)
    }

    @Test
    fun `新的一組兩腳和種類都要填`() {
        assertRejected(input.copy(buyPremiumText = ""), "買方點數要是數字，最多兩位小數")
        assertRejected(input.copy(sellPremiumText = "", buyPremiumText = ""), "賣方點數要是數字，最多兩位小數")
        assertRejected(input.copy(expiryKind = null), "請選週三選、週五選或月選")
        assertRejected(input.copy(feeText = ""), "每口手續費要是整數")
    }

    @Test
    fun `舊紀錄兩腳空白就照舊 補填了才算`() {
        val old = input.copy(premiumText = "39", sellPremiumText = "", buyPremiumText = "", expiryKind = null, feeText = "", entryOptional = true)
        assertEquals(3_900L, old.toSpread().premiumTimes100)
        assertNull(old.toSpread().entry)

        val filled = old.copy(sellPremiumText = "100", buyPremiumText = "61", expiryKind = OptionExpiryKind.WEDNESDAY, feeText = "18")
        assertEquals(OptionEntry(10_000L, 6_100L, OptionExpiryKind.WEDNESDAY, 18L), filled.toSpread().entry)
        // 只填一腳不算補好，要擋
        assertRejected(old.copy(sellPremiumText = "100"), "買方點數要是數字，最多兩位小數")
    }
}
