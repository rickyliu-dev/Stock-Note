package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.HedgeCashAccountConfig
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.ReservePoolClaims
import com.example.stock.core.domain.hedge.model.SpotAccount
import com.example.stock.core.domain.hedge.model.SpotHolding
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 預期值來自 docs/避險功能架構.md 10.6b（卡 29；卡 53 改 T 公式）。T 比例 33.33%、基準 300%、下限 200%、賣出上限 20% */
class ReservePoolCalculatorTest {

    private val rules = HedgeRules.DEFAULT

    private fun margin(equity: Long, original: Long) =
        MarginRecord(date = LocalDate(2026, 11, 21), equity = equity, originalMarginTotal = original)

    private fun holding(symbol: String, value: Long) =
        SpotHolding(accountId = 1L, symbol = symbol, shares = BigDecimal.ONE, price = BigDecimal(value))

    private fun pool(
        cash: Long,
        margin: MarginRecord?,
        base: Long = 0L,
        notional: Long = 0L,
        holdings: List<SpotHolding> = emptyList(),
        rules: HedgeRules = this.rules,
        addLots: Long = 0L,
        marginPerLot: Long = 0L,
        claims: ReservePoolClaims = ReservePoolClaims.NONE
    ) = ReservePoolCalculator.calculate(
        cash, base, margin, notional, holdings, rules, hasCashAccount = true, addLots, marginPerLot, claims
    )

    @Test
    fun `現金合計 只算勾選的新台幣且開現金管理的帳戶`() {
        val accounts = listOf(
            SpotAccount(1L, "A", "TWD", cashManagementEnabled = true),
            SpotAccount(2L, "B", "TWD", cashManagementEnabled = true),
            SpotAccount(3L, "C", "USD", cashManagementEnabled = true)
        )
        val balances = mapOf(1L to BigDecimal(50_000), 2L to BigDecimal(30_000), 3L to BigDecimal(1_000))
        val configs = listOf(HedgeCashAccountConfig(1L, true), HedgeCashAccountConfig(3L, true))

        val rows = HedgeCashAccountCalculator.rows(accounts, balances, configs)

        assertEquals(50_000L, HedgeCashAccountCalculator.cashTotal(rows))
        val c = rows.single { it.accountId == 3L }
        assertFalse(c.isSelectable)
        assertFalse(c.included)
    }

    @Test
    fun `沒開現金管理的帳戶不能勾 也沒有現金`() {
        val rows = HedgeCashAccountCalculator.rows(
            listOf(SpotAccount(1L, "A", "TWD", cashManagementEnabled = false)),
            mapOf(1L to BigDecimal(50_000)),
            listOf(HedgeCashAccountConfig(1L, true))
        )

        assertEquals(HedgeCashAccountCalculator.REASON_NO_CASH_MANAGEMENT, rows.single().disabledReason)
        assertNull(rows.single().cashBalance)
        assertEquals(0L, HedgeCashAccountCalculator.cashTotal(rows))
    }

    // ---------- 卡 53：T = 避險基礎 × 33.33% ----------

    @Test
    fun `T 與達成率 避險基礎 1070000 總池 145000`() {
        val result = pool(cash = 50_000L, margin = margin(95_000L, 30_000L), base = 1_070_000L)

        assertEquals(145_000L, result.pool)
        assertEquals(356_631L, result.reserveTarget)
        assertEquals(BigDecimal("40.66"), result.achievementRate!!.movePointRight(2).setScale(2, java.math.RoundingMode.HALF_UP))
        assertEquals(211_631L, result.gap)
        assertFalse(result.reachedTarget)
    }

    @Test
    fun `總池剛好等於 T 差額 0 已達 T`() {
        val result = pool(cash = 4_990L, margin = margin(95_000L, 30_000L), base = 300_000L)

        assertEquals(99_990L, result.pool)
        assertEquals(99_990L, result.reserveTarget)
        assertEquals(0L, result.difference)
        assertEquals(0L, result.buyable)
        assertEquals(0L, result.gap)
        assertTrue(result.reachedTarget)
    }

    @Test
    fun `沒有勾選避險標的 T 為 0 達成率 null 不給建議`() {
        val result = pool(cash = 50_000L, margin = margin(95_000L, 30_000L), base = 0L)

        assertEquals(0L, result.reserveTarget)
        assertNull(result.achievementRate)
        assertFalse(result.hasBaseValue)
        assertFalse(result.hasAdvice)
    }

    @Test
    fun `可買 全用現金`() {
        val result = pool(cash = 50_000L, margin = margin(95_000L, 30_000L), base = 300_000L)

        assertEquals(145_000L, result.pool)
        assertEquals(99_990L, result.reserveTarget)
        assertEquals(45_010L, result.buyable)
        assertEquals(45_010L, result.buyFromCash)
        assertEquals(0L, result.buyFromWithdraw)
    }

    @Test
    fun `可買 要出金 不超過可出金不加註`() {
        val result = pool(cash = 10_000L, margin = margin(150_000L, 30_000L), base = 300_000L)

        assertEquals(160_000L, result.pool)
        assertEquals(60_010L, result.buyable)
        assertEquals(10_000L, result.buyFromCash)
        assertEquals(50_010L, result.buyFromWithdraw)
        assertEquals(60_000L, result.withdrawable)
        assertFalse(result.withdrawExceedsBase)
    }

    // ---------- 2026-12-30：可買回 = 溢出 − 還沒花的可花 ----------

    @Test
    fun `可買回 先扣還沒花的可花 預留金不扣`() {
        val result = pool(
            cash = 50_000L, margin = margin(95_000L, 30_000L), base = 300_000L,
            claims = ReservePoolClaims(unspent = 5_010L, reserved = 4_000L)
        )

        assertEquals(45_010L, result.difference)
        assertEquals(40_000L, result.buyable)
        assertEquals(40_000L, result.buyFromCash)
        // 現金 50,000 ＋ 可出金 5,000 − 可花 5,010
        assertEquals(49_990L, result.safeToTake)
        assertFalse(result.withdrawExceedsBase)
    }

    @Test
    fun `溢出的不夠付可花 可買回 0 不是負數`() {
        val result = pool(
            cash = 50_000L, margin = margin(95_000L, 30_000L), base = 300_000L,
            claims = ReservePoolClaims(unspent = 60_000L, reserved = 0L)
        )

        assertEquals(0L, result.buyable)
        assertEquals(0L, result.gap)
        assertEquals(0L, result.buyFromWithdraw)
        assertFalse(result.withdrawExceedsBase)
    }

    @Test
    fun `可買回比維持率能拿的多 只先拿安全的部分`() {
        // 總池 105,000、T 33,330 → 溢出 71,670；現金 10,000 ＋ 可出金 5,000 = 15,000
        val result = pool(cash = 10_000L, margin = margin(95_000L, 30_000L), base = 100_000L)

        assertEquals(71_670L, result.buyable)
        assertTrue(result.withdrawExceedsBase)
        assertEquals(15_000L, result.buyableNow)
    }

    @Test
    fun `維持率低於下限 現金先補回基準 剩下的才拿來買回`() {
        // 權益 50,000 < 60,000，補回 90,000 要 40,000；現金 100,000 只剩 60,000 能拿
        val result = pool(cash = 100_000L, margin = margin(50_000L, 30_000L), base = 150_000L)

        assertEquals(100_005L, result.buyable)
        assertEquals(60_000L, result.buyableNow)
        assertTrue(result.withdrawExceedsBase)
    }

    @Test
    fun `沒有部位時沒有維持率要顧 權益都能拿`() {
        val result = pool(cash = 10_000L, margin = margin(95_000L, 0L), base = 100_000L)

        assertEquals(71_670L, result.buyable)
        assertFalse(result.withdrawExceedsBase)
    }

    @Test
    fun `想買完仍達標 權重 1 的先買可買回除以 1 加比例`() {
        val x = ReservePoolCalculator.buyableKeepingTarget(40_000L, 3_333L)
        assertEquals(30_000L, x) // 40,000 ÷ 1.3333 = 30,000.75

        // 買 x 之後的總池仍不低於新的 T
        val before = pool(cash = 50_000L, margin = margin(90_000L, 30_000L), base = 300_030L)
        assertEquals(40_000L, before.buyable)
        val after = pool(cash = 50_000L - x, margin = margin(90_000L, 30_000L), base = 300_030L + x)
        assertTrue(after.reachedTarget)
    }

    @Test
    fun `缺口 賣出參考取賣出上限與缺口較小者`() {
        val result = pool(
            cash = 5_000L, margin = margin(95_000L, 30_000L), base = 400_000L,
            holdings = listOf(holding("00685L", 100_000L))
        )

        assertEquals(100_000L, result.pool)
        assertEquals(133_320L, result.reserveTarget)
        assertEquals(33_320L, result.gap)
        assertEquals(20_000L, result.sellReference)
        assertEquals(0L, result.buyable)
    }

    @Test
    fun `距 200 趴的漲幅`() {
        val result = pool(cash = 0L, margin = margin(95_000L, 30_000L), notional = 307_500L)

        // (95,000 − 60,000) ÷ 307,500 = 11.38…%
        assertEquals(BigDecimal("11.38"), result.distanceToFloor!!.movePointRight(2).setScale(2, java.math.RoundingMode.DOWN))
    }

    @Test
    fun `加空可動用 現金加可出金 不夠的部分要賣`() {
        // 權益 95,000、原始保證金 30,000 → 可出金 5,000
        val result = pool(
            cash = 20_000L, margin = margin(95_000L, 30_000L),
            holdings = listOf(holding("00685L", 100_000L)), addLots = 1L, marginPerLot = 10_000L
        )
        val add = result.addShort!!

        assertEquals(30_000L, add.requiredForSuggested)
        assertEquals(25_000L, add.available)
        assertEquals(1L, add.affordableAddLots)
        assertEquals(5_000L, add.toSell)
    }

    @Test
    fun `少加一口 可動用加賣出上限不夠兩口時只加一口`() {
        val result = pool(
            cash = 20_000L, margin = margin(95_000L, 30_000L),
            holdings = listOf(holding("00685L", 100_000L)), addLots = 2L, marginPerLot = 10_000L
        )
        val add = result.addShort!!

        assertEquals(60_000L, add.requiredForSuggested)
        assertEquals(1L, add.affordableAddLots)
        assertEquals(15_000L, add.shortfall)
    }

    @Test
    fun `改比例 25 趴 T 跟著變`() {
        val result = pool(
            cash = 0L, margin = margin(95_000L, 30_000L), base = 1_070_000L,
            rules = rules.copy(reserveTargetBp = 2_500L)
        )

        assertEquals(267_500L, result.reserveTarget)
    }

    @Test
    fun `沒有維持率紀錄 總池只有現金 T 照避險基礎算 標示沒有紀錄`() {
        val result = pool(cash = 50_000L, margin = null, base = 300_000L)

        assertEquals(50_000L, result.pool)
        assertEquals(99_990L, result.reserveTarget)
        assertFalse(result.hasMarginRecord)
        assertFalse(result.hasAdvice)
        assertNull(result.distanceToFloor)
    }

    @Test
    fun `不用加空時沒有加空資金`() {
        assertNull(pool(cash = 0L, margin = margin(95_000L, 30_000L)).addShort)
        assertTrue(pool(cash = 0L, margin = margin(95_000L, 30_000L), addLots = 1L, marginPerLot = 0L).addShort!!.isMarginPerLotMissing)
    }
}
