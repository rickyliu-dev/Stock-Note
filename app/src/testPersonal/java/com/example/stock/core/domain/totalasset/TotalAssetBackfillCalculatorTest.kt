package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.OptionSpread
import com.example.stock.core.domain.hedge.model.OptionSpreadType
import com.example.stock.core.domain.model.AssetSnapshot
import java.math.BigDecimal
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 整體資產往前推估（2026-12-19）：期貨權益從第一筆真實紀錄往回扣 */
class TotalAssetBackfillCalculatorTest {

    private val srf = FuturesContractSpec(code = "SRF", displayName = "小型 0050 期貨", multiplier = 1000L, proxySymbol = "0050")
    private val mtx = FuturesContractSpec(code = "MTX", displayName = "小台", multiplier = 50L)
    private val specs = listOf(srf, mtx)

    private fun d(day: Int, month: Int = 12) = LocalDate(2026, month, day)

    private val closes0050 = mapOf(
        d(1) to BigDecimal("200"),
        d(10) to BigDecimal("210"),
        d(18) to BigDecimal("190")
    )
    private val closeOf: (String, LocalDate) -> BigDecimal? = { symbol, date -> if (symbol == "0050") closes0050[date] else null }

    private val shortSrf = FuturesPosition(
        contractCode = "SRF", contractMonth = "202612", side = FuturesSide.SHORT, lots = 1L,
        openDate = d(1), openPriceTimes100 = 20_000L
    )
    private val deposit = FuturesCashTransfer(
        date = d(12), direction = FuturesCashTransferDirection.DEPOSIT, amount = 50_000L,
        cashAccountId = 1L, coreTransactionId = null
    )
    private val closedSpread = OptionSpread(
        openDate = d(5), type = OptionSpreadType.CALL, sellStrike = 23_000L, buyStrike = 23_100L, sets = 1L,
        premiumTimes100 = 3_000L, closeDate = d(15), realizedPnl = 3_000L
    )

    private val anchor = TotalAssetSnapshot(date = d(18), futuresEquity = 300_000L, cash = 100_000L, stockValue = 500_000L)

    private fun trend(vararg days: LocalDate) =
        days.map { AssetSnapshot(accountId = 0L, date = it.toString(), totalAssets = 600_000.0, cashBalance = 100_000.0) }

    @Test
    fun `期貨權益往回扣掉之後的損益、入金和選擇權已實現損益`() {
        val result = TotalAssetBackfillCalculator.estimate(
            anchor = anchor,
            trend = trend(d(28, 11), d(1), d(10), d(18)),
            positions = listOf(shortSrf),
            specs = specs,
            spreads = listOf(closedSpread),
            transfers = listOf(deposit),
            debts = emptyList(),
            closeOf = closeOf
        )

        // 11/28 在第一筆期貨紀錄以前、12/18 是真實紀錄那天：都不推估
        assertEquals(listOf(d(1), d(10)), result.map { it.date })
        // 12/1：300,000 −（13,000 − 0）− 50,000
        assertEquals(237_000L, result[0].futuresEquity)
        // 12/10：空單那天虧 10,000（0050 從 200 漲到 210）
        assertEquals(227_000L, result[1].futuresEquity)
        assertTrue(result.all { it.estimated })
        assertEquals(500_000L, result[0].stockValue)
        assertEquals(100_000L, result[0].cash)
        assertEquals(0L, result[0].debt)
    }

    @Test
    fun `小台沒有自己的現貨代號，用 0050 漲跌比例換算`() {
        val longMtx = FuturesPosition(
            contractCode = "MTX", contractMonth = "202612", side = FuturesSide.LONG, lots = 1L,
            openDate = d(1), openPriceTimes100 = 2_000_000L
        )
        // 0050 漲 5% → 小台當作 20,000 × 1.05 = 21,000，多單賺 1,000 點 × 50
        assertEquals(50_000L, TotalAssetBackfillCalculator.cumulativePnl(d(10), listOf(longMtx), specs, emptyList(), closeOf))
    }

    @Test
    fun `那天已經平倉的部位用實際已實現損益`() {
        val closed = shortSrf.copy(closeDate = d(10), closePriceTimes100 = 19_500L, openFeeAndTax = 100L, closeFeeAndTax = 100L)
        // (200 − 195) × 1000 − 200
        assertEquals(4_800L, TotalAssetBackfillCalculator.cumulativePnl(d(18), listOf(closed), specs, emptyList(), closeOf))
    }

    @Test
    fun `查不到那天收盤時那天不畫`() {
        val result = TotalAssetBackfillCalculator.estimate(
            anchor = anchor,
            trend = trend(d(1), d(5), d(10)),
            positions = listOf(shortSrf),
            specs = specs,
            spreads = emptyList(),
            transfers = emptyList(),
            debts = emptyList(),
            closeOf = closeOf
        )
        assertEquals(listOf(d(1), d(10)), result.map { it.date })
        assertNull(TotalAssetBackfillCalculator.cumulativePnl(d(5), listOf(shortSrf), specs, emptyList(), closeOf))
    }

    @Test
    fun `沒有期貨紀錄時期貨一直是第一筆的權益數`() {
        val result = TotalAssetBackfillCalculator.estimate(
            anchor = anchor,
            trend = trend(d(28, 11), d(1)),
            positions = emptyList(),
            specs = specs,
            spreads = emptyList(),
            transfers = emptyList(),
            debts = emptyList(),
            closeOf = closeOf
        )
        assertEquals(listOf(300_000L, 300_000L), result.map { it.futuresEquity })
    }

    @Test
    fun `只查部位開著那些日子的收盤，加上進場日`() {
        val needed = TotalAssetBackfillCalculator.closesNeeded(listOf(d(28, 11), d(10)), d(18), listOf(shortSrf), specs)
        assertEquals(setOf("0050" to d(10), "0050" to d(18), "0050" to d(1)), needed)
    }
}
