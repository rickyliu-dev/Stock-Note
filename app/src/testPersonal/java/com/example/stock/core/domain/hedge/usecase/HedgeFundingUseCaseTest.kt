package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.HedgeCashAccountConfig
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.MaintenanceAction
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.RebalanceReason
import com.example.stock.core.domain.hedge.model.RebalanceRecord
import com.example.stock.core.domain.hedge.model.SpotAccount
import com.example.stock.core.domain.hedge.model.SpotHolding
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 輔助 A：加空資金接上週檢視、規則參數的驗證。
 * 卡 29：資金改由備用金池（reservePool.addShort）提供，活存改讀勾選的現金帳戶；手動活存的測試隨 UpdateHedgeCashBalanceUseCase 一起移除。
 */
class HedgeFundingUseCaseTest {

    private val env = HedgeTestEnvironment()
    private val updateRules = UpdateHedgeRulesUseCase(env.rules, env.ratioPresets, env.withdrawPresets)

    private suspend fun errorOf(block: suspend () -> Unit): Throwable? =
        try {
            block()
            null
        } catch (e: HedgeInputException) {
            e
        }

    /** 卡 29：帳戶 1 開現金管理、現金 [cash]，勾選參與避險 */
    private fun setCash(cash: Long) {
        env.spot.accounts.value = listOf(SpotAccount(1L, "長期", "TWD", cashManagementEnabled = true))
        env.spot.cashBalances.value = mapOf(1L to BigDecimal(cash))
        env.cashAccountConfigs.configs.value = listOf(HedgeCashAccountConfig(1L, true))
    }

    /** 基礎 1,070,000、空 2 口 SRF 102.50（19.2%，低於區間）、已到檢查點 → 建議 3 口（加 1 口） */
    private suspend fun setUpNeedOneMoreLot(marginPerLot: Long = 10_000L) {
        env.rebalanceRecords.add(
            RebalanceRecord(
                date = LocalDate(2026, 11, 2),
                reason = RebalanceReason.INITIAL,
                weightedBaseValue = 900_000L,
                shortNotional = 0L,
                lotsBefore = 0L,
                lotsAfter = 0L,
                ratioBeforeBp = 0L,
                ratioAfterBp = 0L
            )
        )
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 2L)
        env.setManualPrice(10_250L)
        val srf = env.specs.specs.value.first { it.code == "SRF" }
        env.specs.upsert(srf.copy(originalMarginPerLot = marginPerLot))
    }

    @Test
    fun `建議要加空時週檢視帶出資金試算`() = runTest {
        setUpNeedOneMoreLot()
        env.marginRecords.add(MarginRecord(date = LocalDate(2026, 11, 16), equity = 95_000L, originalMarginTotal = 30_000L))
        setCash(30_000L)

        val pool = env.observeOverview().first().reservePool!!
        val funding = pool.addShort

        assertNotNull(funding)
        assertEquals(1L, funding!!.suggestedAddLots)
        assertEquals(30_000L, funding.requiredForSuggested)
        assertEquals(5_000L, pool.withdrawable)
        // 卡 29：可動用 = 現金 30,000 ＋ 可出金 5,000（不再扣保留水位）
        assertEquals(35_000L, funding.available)
        assertEquals(1L, funding.affordableAddLots)
        assertEquals(0L, funding.toSell)
    }

    @Test
    fun `維持率低於下限時週檢視帶出補回動作 現金用勾選的現金帳戶`() = runTest {
        // 卡 54：權益 50,000、原始保證金 30,000（166.67%）→ 補回 300% 需 40,000，現金 20,000，再賣 20,000
        env.marginRecords.add(MarginRecord(date = LocalDate(2026, 11, 16), equity = 50_000L, originalMarginTotal = 30_000L))
        setCash(20_000L)

        val action = env.observeOverview().first().maintenanceAction as MaintenanceAction.TopUp

        assertEquals(40_000L, action.required)
        assertEquals(20_000L, action.fromCash)
        assertEquals(20_000L, action.toSell)
    }

    @Test
    fun `可賣出標的的持股會算進賣出上限`() = runTest {
        setUpNeedOneMoreLot()
        env.spot.holdings.value = env.spot.holdings.value + SpotHolding(
            accountId = 1L, symbol = "00685L", shares = BigDecimal(1_000), price = BigDecimal(150)
        )
        // 可動用 = 現金 20,000 ＋ 可出金 0（沒有維持率紀錄）
        setCash(20_000L)

        val funding = env.observeOverview().first().reservePool!!.addShort!!

        // 00685L 市值 150,000 × 20%
        assertEquals(30_000L, funding.sellCap)
        assertEquals(20_000L, funding.available)
        // 20,000 ＋ 30,000 ≥ 30,000：加得了 1 口，不夠的 10,000 要賣 00685L
        assertEquals(1L, funding.affordableAddLots)
        assertEquals(10_000L, funding.toSell)
    }

    @Test
    fun `比例在區間內或要減空時不產生資金試算`() = runTest {
        setUpNeedOneMoreLot()
        env.addOpenPosition(lots = 2L) // 共 4 口：410,000 → 38.3%，要減空

        val overview = env.observeOverview().first()

        assertTrue(overview.targetLots!!.lotsDiff < 0L)
        assertNull(overview.reservePool!!.addShort)
    }

    @Test
    fun `未到檢查點時不產生資金試算`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 2L)
        env.setManualPrice(10_250L)

        assertNull(env.observeOverview().first().reservePool!!.addShort)
    }

    @Test
    fun `每口原始保證金還是 0 時資金區標示無法試算`() = runTest {
        setUpNeedOneMoreLot(marginPerLot = 0L)

        assertTrue(env.observeOverview().first().reservePool!!.addShort!!.isMarginPerLotMissing)
    }

    @Test
    fun `保留水位超過 100 趴時不儲存`() = runTest {
        assertNotNull(errorOf { updateRules(HedgeRules.DEFAULT.copy(reserveRatioBp = 10_001L)) })
        assertEquals(HedgeRules.DEFAULT, env.rules.rules.value)
    }

    @Test
    fun `出金門檻不大於基準時不儲存`() = runTest {
        // 卡 53：出金門檻 300、基準 300
        val error = errorOf { updateRules(HedgeRules.DEFAULT.copy(withdrawTriggerPct = 300L)) }

        assertEquals("出金門檻要大於基準", error!!.message)
        assertEquals(HedgeRules.DEFAULT, env.rules.rules.value)
    }

    @Test
    fun `賣出上限為 0 時不儲存`() = runTest {
        assertNotNull(errorOf { updateRules(HedgeRules.DEFAULT.copy(sellCapBp = 0L)) })
        assertEquals(HedgeRules.DEFAULT, env.rules.rules.value)
    }

    @Test
    fun `可賣出標的空白時不儲存 有值時去掉空白並轉大寫`() = runTest {
        assertNotNull(errorOf { updateRules(HedgeRules.DEFAULT.copy(sellSymbol = "  ")) })

        updateRules(HedgeRules.DEFAULT.copy(sellSymbol = " 00631l "))

        assertEquals("00631L", env.rules.rules.value.sellSymbol)
    }
}
