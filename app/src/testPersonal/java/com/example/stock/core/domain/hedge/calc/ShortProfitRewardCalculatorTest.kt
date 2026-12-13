package com.example.stock.core.domain.hedge.calc

import org.junit.Assert.assertEquals
import org.junit.Test

/** 說明書 v0.11：空單取利出金 X% 進獎勵帳戶，四捨五入到整數元 */
class ShortProfitRewardCalculatorTest {

    @Test
    fun `預設 10% 出金 10000 拆出 1000`() {
        val split = ShortProfitRewardCalculator.split(10_000L, 10L)
        assertEquals(1_000L, split.reward)
        assertEquals(9_000L, split.toCash)
    }

    @Test
    fun `四捨五入到整數元 0點5 進位`() {
        // 12,345 × 10% = 1,234.5 → 1,235
        val up = ShortProfitRewardCalculator.split(12_345L, 10L)
        assertEquals(1_235L, up.reward)
        assertEquals(11_110L, up.toCash)
        // 12,344 × 10% = 1,234.4 → 1,234
        assertEquals(1_234L, ShortProfitRewardCalculator.split(12_344L, 10L).reward)
        // 1 × 50% = 0.5 → 1；1 × 49% = 0.49 → 0
        assertEquals(1L, ShortProfitRewardCalculator.split(1L, 50L).reward)
        assertEquals(0L, ShortProfitRewardCalculator.split(1L, 49L).reward)
    }

    @Test
    fun `兩邊加起來一定等於出金`() {
        for (amount in listOf(1L, 7L, 99L, 10_001L, 123_457L)) {
            for (pct in 0L..100L) {
                val split = ShortProfitRewardCalculator.split(amount, pct)
                assertEquals(amount, split.reward + split.toCash)
            }
        }
    }

    @Test
    fun `X 是 0 全部回現金帳戶`() {
        val split = ShortProfitRewardCalculator.split(10_000L, 0L)
        assertEquals(0L, split.reward)
        assertEquals(10_000L, split.toCash)
    }

    @Test
    fun `X 是 100 全部進獎勵帳戶`() {
        val split = ShortProfitRewardCalculator.split(10_000L, 100L)
        assertEquals(10_000L, split.reward)
        assertEquals(0L, split.toCash)
    }

    @Test
    fun `X 超出範圍時夾回 0 到 100`() {
        assertEquals(0L, ShortProfitRewardCalculator.split(10_000L, -5L).reward)
        assertEquals(10_000L, ShortProfitRewardCalculator.split(10_000L, 150L).reward)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `金額不是正數時不拆`() {
        ShortProfitRewardCalculator.split(0L, 10L)
    }
}
