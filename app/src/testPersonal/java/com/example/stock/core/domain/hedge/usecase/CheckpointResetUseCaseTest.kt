package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.RebalanceReason
import com.example.stock.core.domain.hedge.model.SpotTrade
import com.example.stock.core.domain.hedge.model.SpotTradeType
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** 卡 55：記錄再平衡存實際市值與空單價位；到檢查點時週檢視帶出增加金額 */
class CheckpointResetUseCaseTest {

    private val env = HedgeTestEnvironment()
    private val recordRebalance = RecordRebalanceUseCase(env.observeOverview, env.rebalanceRecords)

    @Test
    fun `只有 SRF 空單時存參考契約的現價 10250 與實際市值`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L)
        env.setManualPrice(10_250L)

        recordRebalance(RebalanceReason.INITIAL, lotsBefore = 3L)

        val record = env.rebalanceRecords.records.value.single()
        assertEquals(10_250L, record.shortPriceTimes100)
        assertEquals(1_070_000L, record.actualMarketValue)
    }

    @Test
    fun `SRF 與 TMF 空單並存時空單價位存 null`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 1L)
        env.setManualPrice(10_250L)
        env.addOpenPosition(lots = 1L, contractCode = "TMF", side = FuturesSide.SHORT)
        env.setManualPrice(2_300_000L, contractCode = "TMF")

        recordRebalance(RebalanceReason.INITIAL, lotsBefore = 2L)

        assertNull(env.rebalanceRecords.records.value.single().shortPriceTimes100)
    }

    @Test
    fun `到檢查點時帶出增加金額 期間買進扣掉新投入的錢`() = runTest {
        env.clock.today = LocalDate(2026, 12, 1)
        env.setBaseValue(700_000L)
        recordRebalance(RebalanceReason.INITIAL, lotsBefore = 0L)

        env.clock.today = LocalDate(2026, 12, 10)
        env.setBaseValue(820_000L) // 漲 17%：到檢查點
        env.spot.trades.value = listOf(
            SpotTrade(1L, "0050", LocalDate(2026, 12, 5), SpotTradeType.BUY, BigDecimal(20_000))
        )

        val reset = env.observeOverview().first().checkpointReset

        assertNotNull(reset)
        assertEquals(20_000L, reset!!.period.bought)
        assertEquals(100_000L, reset.increase)
    }

    @Test
    fun `舊紀錄沒有實際市值時提示建立起點`() = runTest {
        env.setBaseValue(700_000L)
        recordRebalance(RebalanceReason.INITIAL, lotsBefore = 0L)
        val old = env.rebalanceRecords.records.value.single()
        env.rebalanceRecords.records.value = listOf(old.copy(actualMarketValue = null))
        env.setBaseValue(820_000L)

        val reset = env.observeOverview().first().checkpointReset!!

        assertNull(reset.increase)
        assertEquals(820_000L, reset.actualMarketValue)
    }

    @Test
    fun `未到檢查點時不算增加金額`() = runTest {
        env.setBaseValue(700_000L)
        recordRebalance(RebalanceReason.INITIAL, lotsBefore = 0L)

        assertNull(env.observeOverview().first().checkpointReset)
    }
}
