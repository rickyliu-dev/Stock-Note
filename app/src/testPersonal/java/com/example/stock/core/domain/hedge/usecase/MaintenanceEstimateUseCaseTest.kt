package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 估算維持率（2026-12-17，Ricky 選「只多顯示估算值」）：
 * 輸入本週維持率時存下累計損益與淨入金，之後跟著損益和出入金估算；輸入的維持率、可出金不變。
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
    }

    @Test
    fun `之後損益和出金變了 估算維持率跟著動 輸入的維持率不動`() = runTest {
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
        // 輸入的維持率照舊：90,000 ÷ 30,000 = 300%
        assertEquals(BigDecimal("300.00"), overview.maintenance!!.ratioPct)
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
}
