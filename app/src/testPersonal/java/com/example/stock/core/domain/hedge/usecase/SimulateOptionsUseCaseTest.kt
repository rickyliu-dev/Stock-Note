package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.HedgeCashAccountConfig
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.SpotAccount
import com.example.stock.core.domain.hedge.model.SpotPurchase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 輔助 B：經過週檢視資料的選擇 2／3 試算，以及輸入驗證 */
class SimulateOptionsUseCaseTest {

    private val env = HedgeTestEnvironment()
    private val optionTwo = SimulateOptionTwoUseCase()
    private val optionThree = SimulateOptionThreeUseCase()

    private fun purchase(amount: Long, weightTimes100: Long = 100L, symbol: String = "0050") =
        SpotPurchase(accountId = 1L, symbol = symbol, amount = amount, weightTimes100 = weightTimes100, countsTowardBase = true)

    private fun errorOf(block: () -> Unit): Throwable? =
        try {
            block()
            null
        } catch (e: HedgeInputException) {
            e
        }

    /**
     * 基礎 1,070,000、空 3 口 SRF 現價 102.50（307,500）、可出金 200,000。
     * 有 [cash] 時帳戶 1 開現金管理、勾選參與避險（卡 53：T = 356,631，選擇 2 要有現金總池才高於 T）
     */
    private suspend fun overview(withMargin: Boolean = true, cash: Long? = null): HedgeOverview {
        env.setBaseValue(1_070_000L)
        cash?.let {
            env.spot.accounts.value = listOf(SpotAccount(1L, "長期", "TWD", cashManagementEnabled = true))
            env.spot.cashBalances.value = mapOf(1L to java.math.BigDecimal(it))
            env.cashAccountConfigs.configs.value = listOf(HedgeCashAccountConfig(1L, true))
        }
        env.addOpenPosition(lots = 3L)
        env.setManualPrice(10_250L)
        if (withMargin) {
            // 權益 290,000、原始保證金 30,000 → 可出金 290,000 − 90,000 = 200,000
            env.marginRecords.add(MarginRecord(date = LocalDate(2026, 11, 16), equity = 290_000L, originalMarginTotal = 30_000L))
        }
        return env.observeOverview().first()
    }

    @Test
    fun `選擇 2 經過週檢視資料 出金 100000 新基礎 1170000`() = runTest {
        // 卡 53：加現金 200,000，總池 490,000 − T 356,631 = 可買 133,369
        val result = optionTwo(overview(cash = 200_000L), listOf(purchase(100_000L)))

        assertEquals(133_369L, result.buyable)
        assertEquals(1_170_000L, result.baseAfter)
        assertEquals(200_000L, result.withdrawable)
    }

    @Test
    fun `選擇 2 出金合計超過可出金金額時拒絕`() = runTest {
        // 卡 53：同上加現金 200,000；買 210,000 超過可買 133,369
        val current = overview(cash = 200_000L)

        assertNotNull(errorOf { optionTwo(current, listOf(purchase(150_000L), purchase(60_000L))) })
    }

    @Test
    fun `選擇 2 買進合計剛好等於可買金額可以`() = runTest {
        // 卡 29 改：原本是「剛好等於可出金金額 200,000」。上限改成總池 − T。
        // 卡 53 改：T = 1,070,000 × 33.33% = 356,631；加現金 200,000，總池 490,000 − T = 133,369，全部用現金
        val current = overview(cash = 200_000L)

        val result = optionTwo(current, listOf(purchase(100_000L), purchase(33_369L)))

        assertEquals(133_369L, result.totalAmount)
        assertEquals(133_369L, result.fromCash)
        assertEquals(0L, result.fromWithdraw)
        assertFalse(result.withdrawExceedsBase)
    }

    // ---------- 卡 29：選擇 2 上限 = 總池 − T（架構 10.6b 四列；卡 53 改 T = 避險基礎 × 33.33%） ----------

    /** 避險基礎 [base]；帳戶 1 開現金管理、現金 [cash]、勾選參與避險；有 [margin] 時加一筆維持率紀錄 */
    private suspend fun poolOverview(cash: Long, margin: Pair<Long, Long>?, base: Long): HedgeOverview {
        env.setBaseValue(base)
        env.spot.accounts.value = listOf(SpotAccount(1L, "長期", "TWD", cashManagementEnabled = true))
        env.spot.cashBalances.value = mapOf(1L to java.math.BigDecimal(cash))
        env.cashAccountConfigs.configs.value = listOf(HedgeCashAccountConfig(1L, true))
        margin?.let { (equity, original) ->
            env.marginRecords.add(MarginRecord(date = LocalDate(2026, 11, 21), equity = equity, originalMarginTotal = original))
        }
        return env.observeOverview().first()
    }

    @Test
    fun `選擇 2 上限 先用現金 不夠才出金`() = runTest {
        val result = optionTwo(
            poolOverview(cash = 10_000L, margin = 150_000L to 30_000L, base = 300_000L),
            listOf(purchase(20_000L))
        )

        assertEquals(60_010L, result.buyable)
        assertEquals(10_000L, result.fromCash)
        assertEquals(10_000L, result.fromWithdraw)
    }

    @Test
    fun `選擇 2 超過可買金額時拒絕`() = runTest {
        val current = poolOverview(cash = 10_000L, margin = 150_000L to 30_000L, base = 300_000L)

        val error = errorOf { optionTwo(current, listOf(purchase(70_000L))) }
        assertTrue(error!!.message!!.contains("超過可買金額 60010"))
    }

    @Test
    fun `選擇 2 總池低於 T 有缺口時不能試算買進`() = runTest {
        val current = poolOverview(cash = 5_000L, margin = 95_000L to 30_000L, base = 400_000L)

        assertEquals(133_320L, current.reservePool!!.reserveTarget)
        assertEquals(33_320L, current.reservePool!!.gap)
        assertNotNull(errorOf { optionTwo(current, listOf(purchase(1_000L))) })
    }

    @Test
    fun `選擇 2 沒有維持率紀錄時 上限是現金減 T`() = runTest {
        // 卡 53（使用者選 A）：沒有維持率紀錄時 T 照算；現金 150,000 − T 99,990 = 50,010
        val result = optionTwo(poolOverview(cash = 150_000L, margin = null, base = 300_000L), listOf(purchase(20_000L)))

        assertEquals(50_010L, result.buyable)
        assertEquals(20_000L, result.fromCash)
        assertEquals(0L, result.fromWithdraw)
        assertFalse(result.hasMarginRecord)
    }

    @Test
    fun `選擇 2 金額不是正數 沒有任何一檔 沒有維持率紀錄時拒絕`() = runTest {
        val current = overview()
        assertNotNull(errorOf { optionTwo(current, listOf(purchase(-1L))) })
        assertNotNull(errorOf { optionTwo(current, listOf(purchase(0L))) })
        assertNotNull(errorOf { optionTwo(current, emptyList()) })

        val noMargin = HedgeTestEnvironment().let { other ->
            other.setBaseValue(1_070_000L)
            other.observeOverview().first()
        }
        assertNotNull(errorOf { optionTwo(noMargin, listOf(purchase(1_000L))) })
    }

    @Test
    fun `選擇 3 目前規模每口佔 9_58 趴 未開放`() = runTest {
        val eligibility = optionThree.eligibility(overview())

        assertFalse(eligibility.isOpen)
    }

    @Test
    fun `選擇 3 門檻改成 10 趴後開放`() = runTest {
        env.rules.rules.value = HedgeRules.DEFAULT.copy(optionThreeMaxBp = 1_000L)

        assertTrue(optionThree.eligibility(overview()).isOpen)
    }

    @Test
    fun `選擇 3 平 1 口後淨空單名目減少一口`() = runTest {
        val result = optionThree(overview(), 1L)

        assertEquals(307_500L, result.netShortBefore)
        assertEquals(205_000L, result.netShortAfter)
    }

    @Test
    fun `選擇 3 平倉口數超過空單口數或不是正數時拒絕`() = runTest {
        val current = overview()

        assertEquals(3L, optionThree.closableLots(current))
        assertNotNull(errorOf { optionThree(current, 4L) })
        assertNotNull(errorOf { optionThree(current, 0L) })
    }

    @Test
    fun `試算不會改動任何部位`() = runTest {
        val current = overview()
        val before = env.positions.positions.value

        optionThree(current, 2L)

        assertEquals(before, env.positions.positions.value)
    }

    @Test
    fun `規則驗證 選擇 3 門檻為 0 或預設買進標的空白時不儲存 有值時轉大寫`() = runTest {
        val update = UpdateHedgeRulesUseCase(env.rules, env.ratioPresets, env.withdrawPresets)
        assertNotNull(
            try { update(HedgeRules.DEFAULT.copy(optionThreeMaxBp = 0L)); null } catch (e: HedgeInputException) { e }
        )
        assertNotNull(
            try { update(HedgeRules.DEFAULT.copy(defaultBuySymbol = " ")); null } catch (e: HedgeInputException) { e }
        )

        update(HedgeRules.DEFAULT.copy(defaultBuySymbol = " 006208 "))

        assertEquals("006208", env.rules.rules.value.defaultBuySymbol)
    }
}
