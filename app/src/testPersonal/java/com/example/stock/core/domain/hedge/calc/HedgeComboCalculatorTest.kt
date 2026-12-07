package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.ComboContract
import com.example.stock.core.domain.hedge.model.ComboLeg
import com.example.stock.core.domain.hedge.model.ComboPriceSource
import com.example.stock.core.domain.hedge.model.HedgeRules
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 雜項 23：區間 25%–35%、目標 30% */
class HedgeComboCalculatorTest {

    private val rules = HedgeRules(lowerBandBp = 2500L, targetBp = 3000L, upperBandBp = 3500L)

    private fun contract(code: String, perLot: Long, held: Long = 0L, margin: Long = 0L) = ComboContract(
        contractCode = code,
        notionalPerLot = BigDecimal(perLot),
        heldShortLots = held,
        marginPerLot = margin,
        priceSource = ComboPriceSource.POSITION,
        priceMonth = "202612"
    )

    private val tx = contract("TX", 4_400_000L)
    private val mtx = contract("MTX", 1_100_000L)
    private val tmf = contract("TMF", 220_000L)
    private val srf = contract("SRF", 102_500L)

    private fun bp(ratio: BigDecimal): Long = HedgeDisplayRounding.ratioToBp(ratio)

    @Test
    fun `總口數一樣時 離目標近的排前面`() {
        // 基礎 3,000,000、目前沒有空單；1 到 3 口都落不進區間
        val combos = HedgeComboCalculator.calculate(3_000_000L, BigDecimal.ZERO, listOf(tx, mtx, tmf, srf), rules)

        assertEquals(3, combos.size)
        assertEquals(listOf(ComboLeg("TMF", 4L)), combos[0].legs) // 880,000 → 29.33%
        assertEquals(2_933L, bp(combos[0].ratioAfter))
        assertEquals(listOf(ComboLeg("TMF", 3L), ComboLeg("SRF", 1L)), combos[1].legs) // 762,500 → 25.42%
        assertEquals(2_542L, bp(combos[1].ratioAfter))
        assertEquals(4L, combos[1].totalLots)
        // 5 口裡 3 微台 2 SRF（28.83%）比 4 微台 1 SRF（32.75%）近
        assertEquals(listOf(ComboLeg("TMF", 3L), ComboLeg("SRF", 2L)), combos[2].legs)
    }

    @Test
    fun `空小台 2 口 多 SRF 3 口 加 1 口微台就進區間`() {
        // 基礎 8,000,000；目前淨名目 2,200,000 − 307,500 = 1,892,500（23.66%）
        val combos = HedgeComboCalculator.calculate(
            8_000_000L, BigDecimal(1_892_500), listOf(tx, mtx.copy(heldShortLots = 2L), tmf, srf), rules
        )

        assertEquals(listOf(ComboLeg("TMF", 1L)), combos.first().legs) // 2,112,500 → 26.41%
        assertEquals(2_641L, bp(combos.first().ratioAfter))
    }

    @Test
    fun `高於區間時減空 不超過持有口數`() {
        // 空 SRF 5 口 = 512,500 → 47.9%；減 2 口 → 307,500（28.74%）
        val combos = HedgeComboCalculator.calculate(1_070_000L, BigDecimal(512_500), listOf(srf.copy(heldShortLots = 5L)), rules)

        assertEquals(listOf(ComboLeg("SRF", -2L)), combos.first().legs)
        assertTrue(combos.all { combo -> combo.legs.all { it.lotsChange >= -5L } })
    }

    @Test
    fun `持有口數不夠減時 不列組合`() {
        // 只持有 1 口 SRF，減完還是 410,000（38.3%），加空只會更高
        val combos = HedgeComboCalculator.calculate(
            1_070_000L, BigDecimal(512_500), listOf(srf.copy(heldShortLots = 1L), tmf), rules
        )

        assertTrue(combos.isEmpty())
    }

    @Test
    fun `沒有能落進區間的組合時回傳空清單`() {
        // 基礎 1,000,000，只有小台：1 口就 110%
        assertTrue(HedgeComboCalculator.calculate(1_000_000L, BigDecimal.ZERO, listOf(mtx), rules).isEmpty())
    }

    @Test
    fun `需要的原始保證金只算加空的口數`() {
        val combos = HedgeComboCalculator.calculate(
            3_000_000L, BigDecimal.ZERO, listOf(tmf.copy(marginPerLot = 13_000L), srf.copy(marginPerLot = 8_700L)), rules
        )

        assertEquals(52_000L, combos[0].marginRequired) // 4 × 13,000
        assertEquals(47_700L, combos[1].marginRequired) // 3 × 13,000 ＋ 1 × 8,700
    }

    @Test
    fun `加空的契約沒有設定保證金時是 null`() {
        val combos = HedgeComboCalculator.calculate(3_000_000L, BigDecimal.ZERO, listOf(tmf, srf), rules)

        assertNull(combos[0].marginRequired)
    }

    @Test
    fun `最多列 3 個`() {
        // 基礎很大、SRF 一口很小，落進區間的組合很多
        val combos = HedgeComboCalculator.calculate(10_000_000L, BigDecimal.ZERO, listOf(tmf, srf), rules)

        assertEquals(3, combos.size)
        assertTrue(combos.zipWithNext().all { (a, b) -> a.totalLots <= b.totalLots })
    }

    @Test
    fun `避險基礎是 0 或沒有契約時不給組合`() {
        assertTrue(HedgeComboCalculator.calculate(0L, BigDecimal.ZERO, listOf(srf), rules).isEmpty())
        assertTrue(HedgeComboCalculator.calculate(1_070_000L, BigDecimal.ZERO, emptyList(), rules).isEmpty())
    }
}
