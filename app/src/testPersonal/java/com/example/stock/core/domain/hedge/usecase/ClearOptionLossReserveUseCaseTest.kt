package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.FakeCoreSpotBuyWriter
import com.example.stock.core.domain.hedge.fake.FakeOptionIncomeTransferRepository
import com.example.stock.core.domain.hedge.fake.FakeOptionRentConfigRepository
import com.example.stock.core.domain.hedge.fake.FakeOptionReserveClearRepository
import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionRentOverview
import com.example.stock.core.domain.hedge.model.OptionReserveClear
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 虧損準備歸零（2026-12-24 Ricky：不再留虧損準備，舊的餘額直接歸零，按錯要能還原） */
class ClearOptionLossReserveUseCaseTest {

    private val env = HedgeTestEnvironment()
    private val spreads = env.optionSpreads
    private val config = FakeOptionRentConfigRepository()
    private val clears = FakeOptionReserveClearRepository()
    private val observe = ObserveOptionRentUseCase(
        spreads, config, FakeOptionIncomeTransferRepository(), clears, env.observeOverview, env.clock, FakeCoreSpotBuyWriter()
    )
    private val clear = ClearOptionLossReserveUseCase(observe, clears, env.clock)
    private val save = SaveOptionSpreadUseCase(spreads, config)

    private val noKeep = OptionRentConfig.DEFAULT.copy(rentKeepBp = 0L, rentBuyBackBp = 6_000L)
    private val today = LocalDate(2026, 12, 24)

    @Before
    fun setUp() {
        env.setBaseValue(1_000_000L)
        env.clock.today = today
    }

    private suspend fun overview(): OptionRentOverview = observe().first()

    /** 沒取利、已平倉的一組：獲利全是租金，虧損全部超過預留金 */
    private suspend fun settle(pnl: Long, day: Int = 23) = save(
        OptionSpread(
            openDate = LocalDate(2026, 12, 1), type = OptionSpreadType.CALL, sellStrike = 39_100L, buyStrike = 39_200L, sets = 1L,
            premiumTimes100 = 2_000L, closeDate = LocalDate(2026, 12, day), realizedPnl = pnl
        )
    )

    @Test
    fun `歸零記下日期和金額 只有虧損準備餘額變 那行藏起來 還原全部回來`() = runTest {
        settle(3_000L)
        config.save(noKeep)
        val before = overview()
        assertEquals(1_000L, before.allocation.lossReserveBalance)
        assertTrue(before.showsLossReserve)

        clear()

        val after = overview()
        assertEquals(listOf(OptionReserveClear(id = 1L, date = today, amount = 1_000L)), after.reserveClears)
        assertEquals(0L, after.allocation.lossReserveBalance)
        assertFalse(after.showsLossReserve)
        assertEquals(before.allocation, after.allocation.copy(lossReserveCleared = 0L))
        assertEquals(before.allocation.spendOwed, after.allocation.spendOwed)
        assertEquals(before.allocation.rolledIntoPool, after.allocation.rolledIntoPool)
        assertEquals(before.cumulativeNetRent, after.cumulativeNetRent)
        assertTrue(env.futuresTransfers.transfers.value.isEmpty())

        clears.delete(1L)
        assertEquals(before, overview())
    }

    @Test
    fun `連按兩次只記一筆 餘額是 0 或負數不記`() = runTest {
        clear()
        assertTrue(clears.clears.value.isEmpty())

        settle(3_000L)
        launch { clear() }
        launch { clear() }
        testScheduler.advanceUntilIdle()
        assertEquals(1, clears.clears.value.size)

        settle(-1_500L)
        assertEquals(-1_500L, overview().allocation.lossReserveBalance)
        clear()
        assertEquals(1, clears.clears.value.size)
    }

    @Test
    fun `歸零後又虧超過預留金 就算不留存也照樣顯示負數`() = runTest {
        settle(3_000L, day = 16)
        config.save(noKeep)
        clear()
        settle(-1_500L)
        val overview = overview()
        assertEquals(-1_500L, overview.allocation.lossReserveBalance)
        assertTrue(overview.showsLossReserve)
    }

    @Test
    fun `不留存時新的結算不會讓那行回來 改回要留存只算新的`() = runTest {
        settle(3_000L, day = 9)
        config.save(noKeep)
        clear()
        settle(900L, day = 16)
        assertFalse(overview().showsLossReserve)

        config.save(OptionRentConfig.DEFAULT)
        assertTrue(overview().showsLossReserve)
        assertEquals(0L, overview().allocation.lossReserveBalance)
        settle(600L)
        assertEquals(200L, overview().allocation.lossReserveBalance)

        // 再歸零一次，兩筆紀錄都在，新的在前
        env.clock.today = LocalDate(2026, 12, 30)
        clear()
        assertEquals(listOf(200L, 1_000L), overview().reserveClears.map { it.amount })
        assertEquals(0L, overview().allocation.lossReserveBalance)
    }

    @Test
    fun `歸零後刪掉以前的組 留存變少 餘額不會變成負的`() = runTest {
        settle(3_000L, day = 16)
        val second = settle(1_500L)
        config.save(noKeep)
        clear()
        assertEquals(1_500L, clears.clears.value.single().amount)
        spreads.delete(second)
        assertEquals(0L, overview().allocation.lossReserveBalance)
        assertFalse(overview().showsLossReserve)
    }
}
