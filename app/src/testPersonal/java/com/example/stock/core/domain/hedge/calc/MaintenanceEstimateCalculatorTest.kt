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

/** 估算維持率（2026-12-17）：輸入的權益數 + 之後的損益變化 + 之後的淨入金 */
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

    private fun spread(closed: Boolean, realized: Long?) = OptionSpread(
        openDate = day,
        type = OptionSpreadType.entries.first(),
        sellStrike = 23_000L,
        buyStrike = 23_100L,
        sets = 1L,
        premiumTimes100 = 1_200L,
        closeDate = if (closed) day else null,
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
