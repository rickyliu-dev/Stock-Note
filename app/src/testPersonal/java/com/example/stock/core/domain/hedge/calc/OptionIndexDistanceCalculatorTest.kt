package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionIndexZone
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 2026-12-15 Ricky：複式看加權指數，碰到 SC 取利、碰到 BC 考慮提前平倉 */
class OptionIndexDistanceCalculatorTest {

    private fun spread(type: OptionSpreadType, sell: Long, buy: Long, id: Long = 1L) = OptionSpread(
        id = id,
        openDate = LocalDate(2026, 12, 14),
        type = type,
        sellStrike = sell,
        buyStrike = buy,
        sets = 1L,
        premiumTimes100 = 1_000L
    )

    @Test
    fun `Bear Call 指數在 SC 下面 安全 算出兩個距離`() {
        val d = OptionIndexDistanceCalculator.of(spread(OptionSpreadType.CALL, 28_000L, 28_100L), BigDecimal("27850.40"))
        assertEquals(150L, d.toSell)
        assertEquals(250L, d.toBuy)
        assertEquals(OptionIndexZone.SAFE, d.zone)
    }

    @Test
    fun `Bear Call 指數剛好碰到 SC 算碰到`() {
        val d = OptionIndexDistanceCalculator.of(spread(OptionSpreadType.CALL, 28_000L, 28_100L), BigDecimal("28000"))
        assertEquals(OptionIndexZone.SELL_TOUCHED, d.zone)
        assertEquals(100L, d.toBuy)
    }

    @Test
    fun `Bear Call 指數超過 BC 算碰到 BC`() {
        val d = OptionIndexDistanceCalculator.of(spread(OptionSpreadType.CALL, 28_000L, 28_100L), BigDecimal("28150"))
        assertEquals(OptionIndexZone.BUY_TOUCHED, d.zone)
        assertEquals(-50L, d.toBuy)
    }

    @Test
    fun `Bull Put 方向相反 指數往下才靠近`() {
        val d = OptionIndexDistanceCalculator.of(spread(OptionSpreadType.PUT, 27_000L, 26_900L), BigDecimal("27200"))
        assertEquals(200L, d.toSell)
        assertEquals(300L, d.toBuy)
        assertEquals(OptionIndexZone.SAFE, d.zone)
    }

    @Test
    fun `最近的一組 碰到的優先 其次離 SC 最近`() {
        val far = spread(OptionSpreadType.CALL, 29_000L, 29_100L, id = 1L)
        val near = spread(OptionSpreadType.CALL, 28_200L, 28_300L, id = 2L)
        val touched = spread(OptionSpreadType.CALL, 27_900L, 28_300L, id = 3L)
        val index = BigDecimal("28000")
        assertEquals(2L, OptionIndexDistanceCalculator.nearest(listOf(far, near), index)!!.first.id)
        assertEquals(3L, OptionIndexDistanceCalculator.nearest(listOf(far, near, touched), index)!!.first.id)
    }

    @Test
    fun `沒有指數 回 null`() {
        assertNull(OptionIndexDistanceCalculator.nearest(listOf(spread(OptionSpreadType.CALL, 1L, 2L)), null))
    }
}
