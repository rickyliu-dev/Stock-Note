package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesEquityDrivers
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 估算維持率（2026-12-17）：輸入的權益總值 + 之後的損益變化 + 之後的淨入金；輸入時開著的收租價差不重複算（2026-12-18） */
class MaintenanceEstimateCalculatorTest {

    private val rules = HedgeRules()
    private val day = LocalDate(2026, 12, 10)

    private fun record(pnlAt: Long?, transfersAt: Long?) = MarginRecord(
        date = day,
        equity = 90_000L,
        originalMarginTotal = 30_000L,
        futuresPnlAtRecord = pnlAt,
        netTransfersAtRecord = transfersAt
    )

    private fun position(closed: Boolean = false) = FuturesPosition(
        contractCode = "SRF",
        contractMonth = "202612",
        side = FuturesSide.SHORT,
        lots = 1L,
        openDate = day,
        openPriceTimes100 = 10_000L,
        closeDate = if (closed) day else null,
        closePriceTimes100 = if (closed) 9_900L else null,
        closeFeeAndTax = if (closed) 0L else null
    )

    private val spec = FuturesContractSpec(code = "SRF", displayName = "小型 0050 期貨", multiplier = 1000L)

    private fun valuation(position: FuturesPosition, profit: Long?) =
        FuturesPositionValuation(position, if (profit == null) null else spec, null, null, profit)

    private fun spread(closed: Boolean, realized: Long?) =
        spread(id = 0L, openDate = day, closeDate = if (closed) day else null, realized = realized)

    private fun spread(id: Long, openDate: LocalDate, closeDate: LocalDate?, realized: Long?) = OptionSpread(
        id = id,
        openDate = openDate,
        type = OptionSpreadType.entries.first(),
        sellStrike = 23_000L,
        buyStrike = 23_100L,
        sets = 1L,
        premiumTimes100 = 1_200L,
        closeDate = closeDate,
        realizedPnl = realized
    )

    @Test
    fun `估算權益數 = 輸入的權益數 + 損益變化 + 淨入金變化`() {
        val estimate = MaintenanceEstimateCalculator.estimate(
            record = record(pnlAt = 5_000L, transfersAt = 0L),
            drivers = FuturesEquityDrivers(totalPnl = 20_000L, netTransfers = -10_000L),
            currentOriginalMarginTotal = null,
            rules = rules
        )!!
        assertEquals(15_000L, estimate.pnlChange)
        assertEquals(-10_000L, estimate.netTransferChange)
        assertEquals(95_000L, estimate.equity)
        assertEquals(30_000L, estimate.originalMarginTotal)
        assertEquals(BigDecimal("316.67"), estimate.maintenance.ratioPct)
    }

    @Test
    fun `有目前部位的原始保證金合計時用目前的`() {
        val estimate = MaintenanceEstimateCalculator.estimate(
            record = record(pnlAt = 0L, transfersAt = 0L),
            drivers = FuturesEquityDrivers(totalPnl = 0L, netTransfers = 0L),
            currentOriginalMarginTotal = 45_000L,
            rules = rules
        )!!
        assertEquals(45_000L, estimate.originalMarginTotal)
        assertEquals(BigDecimal("200.00"), estimate.maintenance.ratioPct)
    }

    @Test
    fun `舊紀錄沒有快照 或現在算不出損益時不估算`() {
        val drivers = FuturesEquityDrivers(totalPnl = 0L, netTransfers = 0L)
        assertNull(MaintenanceEstimateCalculator.estimate(record(null, null), drivers, null, rules))
        assertNull(MaintenanceEstimateCalculator.estimate(record(0L, null), drivers, null, rules))
        assertNull(
            MaintenanceEstimateCalculator.estimate(
                record(0L, 0L), FuturesEquityDrivers(totalPnl = null, netTransfers = 0L), null, rules
            )
        )
    }

    @Test
    fun `累計損益加總期貨部位與已平倉收租 未平倉收租不算`() {
        val total = MaintenanceEstimateCalculator.totalPnl(
            valuations = listOf(valuation(position(), 3_000L), valuation(position(closed = true), -1_000L)),
            spreads = listOf(spread(closed = true, realized = 800L), spread(closed = false, realized = null))
        )
        assertEquals(2_800L, total)
    }

    @Test
    fun `找不到契約設定的已平倉部位略過 未平倉的就整個算不出來`() {
        assertEquals(
            3_000L,
            MaintenanceEstimateCalculator.totalPnl(
                listOf(valuation(position(), 3_000L), valuation(position(closed = true), null)), emptyList()
            )
        )
        assertNull(
            MaintenanceEstimateCalculator.totalPnl(
                listOf(valuation(position(), 3_000L), valuation(position(), null)), emptyList()
            )
        )
    }

    @Test
    fun `輸入時還開著的價差平倉後不再加 之後才開的價差照常算`() {
        // 輸入時：期貨損益 0、價差 1 還開著（權利金已在填的權益總值裡）
        val record = record(pnlAt = 0L, transfersAt = 0L).copy(openSpreadIdsAtRecord = setOf(1L))
        val later = LocalDate(2026, 12, 17)
        val spreads = listOf(
            spread(id = 1L, openDate = day, closeDate = later, realized = 1_200L),
            spread(id = 2L, openDate = later, closeDate = later, realized = 800L),
            spread(id = 3L, openDate = later, closeDate = null, realized = null)
        )
        // 現在的累計損益 = 1,200 + 800（未平倉的 3 不算）
        val estimate = MaintenanceEstimateCalculator.estimate(
            record = record,
            drivers = FuturesEquityDrivers(totalPnl = 2_000L, netTransfers = 0L, spreads = spreads),
            currentOriginalMarginTotal = null,
            rules = rules
        )!!
        assertEquals(1_200L, estimate.excludedSpreadPnl)
        assertEquals(800L, estimate.pnlChange)
        assertEquals(90_800L, estimate.equity)
    }

    @Test
    fun `輸入時已經平倉的價差兩邊都有 損益變化不受影響`() {
        val record = record(pnlAt = 500L, transfersAt = 0L).copy(openSpreadIdsAtRecord = emptySet())
        val spreads = listOf(spread(id = 1L, openDate = day, closeDate = day, realized = 500L))
        val estimate = MaintenanceEstimateCalculator.estimate(
            record = record,
            drivers = FuturesEquityDrivers(totalPnl = 500L, netTransfers = 0L, spreads = spreads),
            currentOriginalMarginTotal = null,
            rules = rules
        )!!
        assertEquals(0L, estimate.excludedSpreadPnl)
        assertEquals(0L, estimate.pnlChange)
        assertEquals(90_000L, estimate.equity)
    }

    @Test
    fun `舊紀錄沒存價差 id 時用日期推斷`() {
        val before = LocalDate(2026, 12, 3)
        val after = LocalDate(2026, 12, 17)
        val spreads = listOf(
            spread(id = 1L, openDate = before, closeDate = after, realized = 1_000L), // 輸入時開著 → 排除
            spread(id = 2L, openDate = day, closeDate = after, realized = 300L), // 輸入當天開、之後平 → 排除
            spread(id = 3L, openDate = before, closeDate = day, realized = 200L), // 輸入當天平 → 當作已在快照裡
            spread(id = 4L, openDate = after, closeDate = after, realized = 50L), // 輸入後才開 → 照算
            spread(id = 5L, openDate = before, closeDate = null, realized = null) // 還開著 → 不在累計損益裡
        )
        val excluded = MaintenanceEstimateCalculator.spreadsAlreadyInRecord(
            record(pnlAt = 0L, transfersAt = 0L), spreads
        )
        assertEquals(listOf(1L, 2L), excluded.map { it.id })
    }

    @Test
    fun `有存 id 時照 id 不看日期`() {
        val spreads = listOf(
            spread(id = 1L, openDate = day, closeDate = day, realized = 100L), // 同一天開、輸入後才平
            spread(id = 2L, openDate = day, closeDate = LocalDate(2026, 12, 17), realized = 200L) // 輸入後才開
        )
        val excluded = MaintenanceEstimateCalculator.spreadsAlreadyInRecord(
            record(pnlAt = 0L, transfersAt = 0L).copy(openSpreadIdsAtRecord = setOf(1L)), spreads
        )
        assertEquals(listOf(1L), excluded.map { it.id })
    }

    @Test
    fun `淨入金 = 入金 − 出金`() {
        fun transfer(direction: FuturesCashTransferDirection, amount: Long) = FuturesCashTransfer(
            date = day, direction = direction, amount = amount, cashAccountId = 1L, coreTransactionId = null
        )
        val net = MaintenanceEstimateCalculator.netTransfers(
            listOf(
                transfer(FuturesCashTransferDirection.DEPOSIT, 50_000L),
                transfer(FuturesCashTransferDirection.WITHDRAW, 12_000L),
                transfer(FuturesCashTransferDirection.WITHDRAW, 3_000L)
            )
        )
        assertEquals(35_000L, net)
    }
}
