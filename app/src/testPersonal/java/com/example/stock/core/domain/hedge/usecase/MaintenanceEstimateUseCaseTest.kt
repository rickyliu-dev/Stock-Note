package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.MaintenanceAction
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import com.example.stock.core.domain.totalasset.RecordTotalAssetSnapshotUseCase
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 估算維持率（2026-12-17，Ricky 選「只多顯示估算值」）：
 * 輸入本週維持率時存下累計損益與出入金，之後跟著損益和出入金估算。
 * 2026-12-23：出入金直接改維持率、可出金；損益變化只進估算維持率。
 */
class MaintenanceEstimateUseCaseTest {

    private val env = HedgeTestEnvironment()
    private val addMarginRecord = AddMarginRecordUseCase(env.marginRecords, env.equityDrivers)
    private val day = LocalDate(2026, 12, 10)

    @Test
    fun `輸入維持率時存下當下的累計損益與淨入金`() = runTest {
        env.addOpenPosition(lots = 3L) // SRF 空單 3 口，進場 102.50
        env.setManualPrice(10_000L) // 現價 100.00 → 空單賺 2.5 × 1000 × 3 = 7,500
        env.futuresTransfers.add(
            FuturesCashTransfer(
                date = day, direction = FuturesCashTransferDirection.DEPOSIT, amount = 50_000L,
                cashAccountId = 1L, coreTransactionId = null
            )
        )

        addMarginRecord(day, equity = 95_000L, originalMarginTotal = 30_000L)

        val record = env.marginRecords.records.value.single()
        assertEquals(7_500L, record.futuresPnlAtRecord)
        assertEquals(50_000L, record.netTransfersAtRecord)
        assertEquals(env.futuresTransfers.transfers.value.map { it.id }.toSet(), record.transferIdsAtRecord)
    }

    @Test
    fun `之後損益和出金變了 估算維持率都算 維持率只算出金`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L)
        env.setManualPrice(10_250L) // 損益 0
        addMarginRecord(day, equity = 90_000L, originalMarginTotal = 30_000L)

        env.setManualPrice(10_000L) // 空單賺 7,500
        env.futuresTransfers.add(
            FuturesCashTransfer(
                date = day, direction = FuturesCashTransferDirection.WITHDRAW, amount = 2_500L,
                cashAccountId = 1L, coreTransactionId = null
            )
        )

        val overview = env.observeOverview().first()
        val estimate = overview.maintenanceEstimate!!
        assertEquals(7_500L, estimate.pnlChange)
        assertEquals(-2_500L, estimate.netTransferChange)
        assertEquals(95_000L, estimate.equity)
        assertEquals(BigDecimal("316.67"), estimate.maintenance.ratioPct)
        // 維持率只扣出金：87,500 ÷ 30,000
        assertEquals(87_500L, overview.marginEquity)
        assertEquals(BigDecimal("291.67"), overview.maintenance!!.ratioPct)
    }

    private fun openSpread(openDate: LocalDate) = OptionSpread(
        openDate = openDate,
        type = OptionSpreadType.entries.first(),
        sellStrike = 23_000L,
        buyStrike = 23_100L,
        sets = 1L,
        premiumTimes100 = 1_200L
    )

    @Test
    fun `輸入時開著的收租價差平倉後不重複算 之後才開的照算`() = runTest {
        env.addOpenPosition(lots = 3L)
        env.setManualPrice(10_250L) // 期貨損益 0
        val openAtRecord = env.optionSpreads.add(openSpread(day))
        addMarginRecord(day, equity = 90_000L, originalMarginTotal = 30_000L)
        assertEquals(setOf(openAtRecord), env.marginRecords.records.value.single().openSpreadIdsAtRecord)

        val later = LocalDate(2026, 12, 17)
        val openedLater = env.optionSpreads.add(openSpread(later))
        env.optionSpreads.update(
            env.optionSpreads.getById(openAtRecord)!!.copy(closeDate = later, realizedPnl = 1_200L)
        )
        env.optionSpreads.update(
            env.optionSpreads.getById(openedLater)!!.copy(closeDate = later, realizedPnl = 800L)
        )

        val estimate = env.observeOverview().first().maintenanceEstimate!!
        assertEquals(1_200L, estimate.excludedSpreadPnl)
        assertEquals(800L, estimate.pnlChange)
        assertEquals(90_800L, estimate.equity)
    }

    @Test
    fun `舊紀錄沒有快照時不估算`() = runTest {
        env.marginRecords.add(MarginRecord(date = day, equity = 90_000L, originalMarginTotal = 30_000L))

        assertNull(env.observeOverview().first().maintenanceEstimate)
    }

    private suspend fun withdraw(amount: Long, date: LocalDate = day): Long = env.futuresTransfers.add(
        FuturesCashTransfer(
            date = date, direction = FuturesCashTransferDirection.WITHDRAW, amount = amount,
            cashAccountId = FuturesCashTransfer.NO_CASH_ACCOUNT, coreTransactionId = null
        )
    )

    /** 2026-12-23 Ricky 的截圖：輸入 65,387／17,400，之後出金 10,112、損益 +200 */
    @Test
    fun `輸入後出金 維持率 狀態 可出金 備用金池直接扣 估算只多損益`() = runTest {
        env.rules.save(env.rules.observe().first().copy(withdrawTriggerPct = 350L))
        env.setBaseValue(1_000_000L)
        env.addOpenPosition(lots = 1L)
        env.setManualPrice(10_250L)
        addMarginRecord(day, equity = 65_387L, originalMarginTotal = 17_400L)
        assertEquals(MaintenanceAction.Withdraw(13_187L), env.observeOverview().first().maintenanceAction)

        withdraw(10_000L)
        withdraw(112L)
        env.setManualPrice(10_230L) // 空單賺 0.2 × 1000

        val overview = env.observeOverview().first()
        assertEquals(65_387L, overview.latestMargin!!.equity)
        assertEquals(-10_112L, overview.marginTransferChange)
        assertEquals(55_275L, overview.marginEquity)
        assertEquals(BigDecimal("317.67"), overview.maintenance!!.ratioPct)
        assertEquals(MaintenanceAction.Hold, overview.maintenanceAction)
        assertEquals(55_275L, overview.reservePool!!.equity)
        assertEquals(55_475L, overview.maintenanceEstimate!!.equity)
        assertEquals(BigDecimal("318.82"), overview.maintenanceEstimate!!.maintenance.ratioPct)
    }

    @Test
    fun `那筆出金修改或刪除 維持率跟著變回來 再輸入一次就重新起算`() = runTest {
        addMarginRecord(day, equity = 90_000L, originalMarginTotal = 30_000L)
        val id = withdraw(10_000L)
        env.futuresTransfers.update(env.futuresTransfers.getById(id)!!.copy(amount = 6_000L))
        assertEquals(84_000L, env.observeOverview().first().marginEquity)

        env.futuresTransfers.delete(id)
        assertEquals(90_000L, env.observeOverview().first().marginEquity)

        withdraw(10_000L)
        addMarginRecord(day, equity = 80_000L, originalMarginTotal = 30_000L)
        assertEquals(80_000L, env.observeOverview().first().marginEquity)
    }

    @Test
    fun `有部位算不出損益時不估算 但出金照樣扣維持率 整體資產也用扣過的`() = runTest {
        env.addOpenPosition(lots = 1L, contractCode = "NOPE")
        addMarginRecord(day, equity = 90_000L, originalMarginTotal = 30_000L)
        withdraw(5_000L)

        val overview = env.observeOverview().first()
        assertNull(overview.maintenanceEstimate)
        assertEquals(85_000L, overview.marginEquity)
        assertEquals(85_000L, RecordTotalAssetSnapshotUseCase.futuresEquity(overview))
    }
}
