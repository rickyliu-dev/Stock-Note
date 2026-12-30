package com.example.stock.feature.hedge.overview

import com.example.stock.core.domain.hedge.fake.FakeOptionReserveClearRepository
import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.HedgeCashAccountConfig
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import com.example.stock.core.domain.hedge.model.SpotAccount
import com.example.stock.core.domain.hedge.usecase.ObserveOptionRentUseCase
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 備用金池那張卡的可買回（2026-12-30）：從各個來源一路算到卡片上的字 */
class HedgeSummaryTextReservePoolTest {

    private val env = HedgeTestEnvironment()
    private val day = LocalDate(2026, 12, 30)

    /** T = 避險基礎 300,000 × 33.33% = 99,990 */
    private suspend fun setUp(cash: Long, equity: Long?, original: Long = 30_000L, base: Long = 300_000L) {
        if (base > 0L) env.setBaseValue(base)
        env.spot.accounts.value = listOf(SpotAccount(1L, "長期", "TWD", cashManagementEnabled = true))
        env.spot.cashBalances.value = mapOf(1L to BigDecimal(cash))
        env.cashAccountConfigs.configs.value = listOf(HedgeCashAccountConfig(1L, true))
        equity?.let { env.marginRecords.add(MarginRecord(date = day, equity = it, originalMarginTotal = original)) }
    }

    /** 沒取利、已平倉的一組，租金照預設比例分：留存、買回 1/3，可花拿剩下的 */
    private suspend fun settleRent(pnl: Long) = env.optionSpreads.add(
        OptionSpread(
            openDate = day, type = OptionSpreadType.CALL, sellStrike = 39_100L, buyStrike = 39_200L, sets = 1L,
            premiumTimes100 = 2_000L, closeDate = day, realizedPnl = pnl
        )
    )

    private suspend fun card() = HedgeSummaryText.reservePool(env.observeOverview().first())

    @Test
    fun `還沒到目標 顯示還差多少 可花不混進去`() = runTest {
        setUp(cash = 20_000L, equity = 60_000L)
        settleRent(3_000L)
        assertEquals("可買回 0，還差 19,990", card().extra)
        assertEquals("達成率 80.01%", card().sub)
    }

    @Test
    fun `溢出後扣掉還沒花的可花 記了可花就不再扣`() = runTest {
        setUp(cash = 50_000L, equity = 95_000L)
        assertEquals("可買回 45,010", card().extra)

        settleRent(3_000L) // 可花 3,000 − 1,000 − 1,000 = 1,000
        assertEquals("可買回 44,010", card().extra)
        assertEquals(SummaryTone.GOOD, card().extraTone)

        env.optionTransfers.add(OptionIncomeTransfer(date = day, kind = OptionIncomeTransferKind.SPEND, amount = 600L))
        env.optionTransfers.add(OptionIncomeTransfer(date = day, kind = OptionIncomeTransferKind.DONATE, amount = 300L))
        assertEquals("可買回 44,910", card().extra)

        // 多花了不會加回來
        env.optionTransfers.add(OptionIncomeTransfer(date = day, kind = OptionIncomeTransferKind.SPEND, amount = 5_000L))
        assertEquals("可買回 45,010", card().extra)
    }

    @Test
    fun `以前的買回紀錄不影響可買回`() = runTest {
        setUp(cash = 50_000L, equity = 95_000L)
        env.optionTransfers.add(OptionIncomeTransfer(date = day, kind = OptionIncomeTransferKind.BUY_BACK, amount = 7_736L))
        assertEquals("可買回 45,010", card().extra)
    }

    @Test
    fun `以前的買回紀錄留在資料庫 但選擇權頁拿不到`() = runTest {
        env.setBaseValue(300_000L)
        env.optionTransfers.add(OptionIncomeTransfer(date = day, kind = OptionIncomeTransferKind.BUY_BACK, amount = 7_736L))
        env.optionTransfers.add(OptionIncomeTransfer(date = day, kind = OptionIncomeTransferKind.SPEND, amount = 600L))
        val observe = ObserveOptionRentUseCase(
            env.optionSpreads, env.optionConfig, env.optionTransfers, FakeOptionReserveClearRepository(), env.observeOverview, env.clock
        )

        assertEquals(listOf(OptionIncomeTransferKind.SPEND), observe().first().transfers.map { it.kind })
        assertEquals(2, env.optionTransfers.items.value.size)
    }

    @Test
    fun `溢出的只夠可花 或剛好達標`() = runTest {
        setUp(cash = 40_490L, equity = 60_000L)
        settleRent(3_000L)
        assertEquals("可買回 0，先留給可花", card().extra)

        env.spot.cashBalances.value = mapOf(1L to BigDecimal(39_990))
        assertEquals("可買回 0，剛好達標", card().extra)
    }

    @Test
    fun `維持率拿不出那麼多 橘字寫最多拿多少`() = runTest {
        setUp(cash = 10_000L, equity = 95_000L, base = 100_000L)
        assertEquals("可買回 71,670，先顧維持率，最多拿 15,000", card().extra)
        assertEquals(SummaryTone.WARN, card().extraTone)
    }

    @Test
    fun `沒輸入維持率或沒勾避險標的 不給數字`() = runTest {
        setUp(cash = 500_000L, equity = null)
        assertEquals("可買回 —，先輸入維持率", card().extra)
    }

    @Test
    fun `沒勾避險標的 不給數字`() = runTest {
        setUp(cash = 500_000L, equity = 95_000L, base = 0L)
        assertEquals("可買回 —，先勾避險標的", card().extra)
    }
}
