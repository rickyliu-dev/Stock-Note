package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.HedgeDisplayRounding
import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.CheckpointStatus
import com.example.stock.core.domain.hedge.model.FuturesQuote
import com.example.stock.core.domain.hedge.model.ComboPriceSource
import com.example.stock.core.domain.hedge.model.ComboLeg
import com.example.stock.core.domain.hedge.model.ContractLots
import com.example.stock.core.domain.hedge.model.FuturesPriceSource
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.HedgeBandStatus
import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.MaintenanceStatus
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.RebalanceReason
import com.example.stock.core.domain.hedge.model.RebalanceRecord
import java.math.BigDecimal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 預期值來自 docs/避險功能架構.md 10.2–10.5、10.7，經過 UseCase 後結果要相同 */
class ObserveHedgeOverviewUseCaseTest {

    private val env = HedgeTestEnvironment()

    private suspend fun overview(): HedgeOverview = env.observeOverview().first()

    private fun baseline(base: Long, date: LocalDate = LocalDate(2026, 11, 2)) = RebalanceRecord(
        date = date,
        reason = RebalanceReason.INITIAL,
        weightedBaseValue = base,
        shortNotional = 0L,
        lotsBefore = 0L,
        lotsAfter = 0L,
        ratioBeforeBp = 0L,
        ratioAfterBp = 0L
    )

    // ---------- 10.2 比例 ----------

    @Test
    fun `基礎 1070000 空 2 口 SRF 現價 102_50 比例 19_2 低於區間`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 2L)
        env.setManualPrice(10_250L)

        val result = overview()

        assertEquals(1_070_000L, result.baseValue)
        assertEquals(205_000L, result.notional.net)
        assertEquals(2L, result.netShortLots)
        assertEquals(HedgeBandStatus.BELOW, result.ratio.status)
        assertEquals(BigDecimal("19.2"), HedgeDisplayRounding.ratioToPercent(result.ratio.ratio!!))
    }

    @Test
    fun `基礎 1070000 空 3 口 比例 28_7 區間內`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L)
        env.setManualPrice(10_250L)

        val result = overview()

        assertEquals(307_500L, result.notional.net)
        assertEquals(HedgeBandStatus.IN_BAND, result.ratio.status)
        assertEquals(BigDecimal("28.7"), HedgeDisplayRounding.ratioToPercent(result.ratio.ratio!!))
    }

    @Test
    fun `基礎 1070000 空 4 口 高於區間`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 4L)
        env.setManualPrice(10_250L)

        val result = overview()

        assertEquals(410_000L, result.notional.net)
        assertEquals(HedgeBandStatus.ABOVE, result.ratio.status)
    }

    @Test
    fun `空 3 口多 1 口時名目與口數都用淨額`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L)
        env.addOpenPosition(lots = 1L, side = FuturesSide.LONG)
        env.setManualPrice(10_250L)

        val result = overview()

        assertEquals(205_000L, result.notional.net)
        assertEquals(2L, result.netShortLots)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `持股或部位變動時會重新輸出`() = runTest {
        env.setBaseValue(1_070_000L)
        env.setManualPrice(10_250L)
        val outputs = mutableListOf<HedgeOverview>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            env.observeOverview().collect { outputs += it }
        }
        assertEquals(HedgeBandStatus.NO_SHORT, outputs.last().ratio.status)

        env.addOpenPosition(lots = 3L)
        assertEquals(HedgeBandStatus.IN_BAND, outputs.last().ratio.status)

        // 現貨下跌，避險基礎變小，同樣的空單比例變高
        env.setBaseValue(800_000L)
        assertEquals(800_000L, outputs.last().baseValue)
        assertEquals(HedgeBandStatus.ABOVE, outputs.last().ratio.status)

        // 改手動現價，空單名目跟著變
        env.setManualPrice(10_000L)
        assertEquals(300_000L, outputs.last().notional.net)
    }

    // ---------- 10.7 空狀態與錯誤 ----------

    @Test
    fun `什麼資料都沒有時每一區都是空狀態 不會當掉`() = runTest {
        val result = overview()

        assertEquals(0L, result.baseValue)
        assertEquals(HedgeBandStatus.NO_BASE, result.ratio.status)
        assertNull(result.ratio.ratio)
        assertNull(result.latestMargin)
        assertNull(result.maintenance)
        assertNull(result.defaultOriginalMarginTotal)
        assertEquals(CheckpointStatus.NoBaseline, result.checkpoint.status)
        assertNull(result.targetLots)
        assertTrue(result.openValuations.isEmpty())
    }

    @Test
    fun `沒有勾選任何避險標的時狀態為 NO_BASE`() = runTest {
        env.setBaseValue(1_070_000L)
        env.configs.configs.value = emptyList()
        env.addOpenPosition(lots = 2L)

        assertEquals(HedgeBandStatus.NO_BASE, overview().ratio.status)
    }

    @Test
    fun `沒有期貨部位時狀態為 NO_SHORT 比例為 0`() = runTest {
        env.setBaseValue(1_070_000L)

        val result = overview()

        assertEquals(HedgeBandStatus.NO_SHORT, result.ratio.status)
        assertEquals(0L, result.notional.net)
        assertEquals(0L, result.netShortLots)
    }

    @Test
    fun `契約設定找不到的部位不計入名目並列在清單`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 2L)
        env.setManualPrice(10_250L)
        val orphanId = env.addOpenPosition(lots = 5L, contractCode = "XYZ")

        val result = overview()

        assertEquals(205_000L, result.notional.net)
        assertEquals(2L, result.netShortLots)
        assertEquals(listOf(orphanId), result.uncomputablePositions.map { it.id })
    }

    @Test
    fun `沒有手動現價時 SRF 用 0050 報價概估`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 2L)
        env.spot.quotePrices.value = mapOf("0050" to BigDecimal("103.00"))

        val result = overview()

        assertEquals(206_000L, result.notional.net)
        assertEquals(FuturesPriceSource.PROXY, result.openValuations.single().price?.source)
        assertFalse(result.hasPositionWithoutPrice)
    }

    @Test
    fun `沒有手動現價也沒有報價時用進場價並標示部分部位無現價`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 2L)

        val result = overview()

        assertEquals(205_000L, result.notional.net)
        assertEquals(FuturesPriceSource.OPEN_PRICE, result.openValuations.single().price?.source)
        assertEquals(0L, result.openValuations.single().profit)
        assertTrue(result.hasPositionWithoutPrice)
    }

    @Test
    fun `已平倉的部位不計入名目`() = runTest {
        env.setBaseValue(1_070_000L)
        val id = env.addOpenPosition(lots = 2L)
        env.setManualPrice(10_250L)
        CloseFuturesPositionUseCase(env.positions)(id, 2L, LocalDate(2026, 11, 10), 10_000L, 40L)

        val result = overview()

        assertEquals(0L, result.notional.net)
        assertEquals(HedgeBandStatus.NO_SHORT, result.ratio.status)
    }

    // ---------- 規則參數 ----------

    @Test
    fun `區間改成 20 到 30 趴後同一組數字的區間狀態跟著改變`() = runTest {
        env.setBaseValue(1_000_000L)
        env.addOpenPosition(lots = 3L)
        env.setManualPrice(11_000L) // 3 口 × 110.00 × 1,000 = 330,000 → 33%

        assertEquals(HedgeBandStatus.IN_BAND, overview().ratio.status)

        UpdateHedgeRulesUseCase(env.rules, env.ratioPresets, env.withdrawPresets)(
            env.rules.rules.value.copy(lowerBandBp = 2000L, targetBp = 2500L, upperBandBp = 3000L)
        )

        assertEquals(HedgeBandStatus.ABOVE, overview().ratio.status)
    }

    // ---------- 10.4 檢查點 ----------

    @Test
    fun `沒有再平衡紀錄時狀態為 NO_BASELINE 且不顯示建議口數`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 2L) // 19.2%，在區間外
        env.setManualPrice(10_250L)

        val result = overview()

        assertEquals(CheckpointStatus.NoBaseline, result.checkpoint.status)
        assertNull(result.targetLots)
    }

    @Test
    fun `避險基礎較上次再平衡上漲剛好 10 趴時到檢查點`() = runTest {
        env.rebalanceRecords.add(baseline(1_070_000L))
        env.setBaseValue(1_177_000L)

        assertEquals(CheckpointStatus.Reached(RebalanceReason.VALUE_MOVE), overview().checkpoint.status)
    }

    @Test
    fun `避險基礎上漲差 1 元不到 10 趴時未到檢查點`() = runTest {
        env.rebalanceRecords.add(baseline(1_070_000L))
        env.setBaseValue(1_176_999L)

        assertEquals(CheckpointStatus.NotReached, overview().checkpoint.status)
    }

    @Test
    fun `避險基礎下跌剛好 10 趴時到檢查點`() = runTest {
        env.rebalanceRecords.add(baseline(1_070_000L))
        env.setBaseValue(963_000L)

        assertEquals(CheckpointStatus.Reached(RebalanceReason.VALUE_MOVE), overview().checkpoint.status)
    }

    @Test
    fun `契約 202612 在 2026-12-14 星期一因結算到檢查點`() = runTest {
        env.rebalanceRecords.add(baseline(1_070_000L))
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L, contractMonth = "202612")
        env.clock.today = LocalDate(2026, 12, 14)

        val result = overview()

        assertEquals(CheckpointStatus.Reached(RebalanceReason.SETTLEMENT), result.checkpoint.status)
        assertEquals(LocalDate(2026, 12, 16), result.checkpoint.nextSettlementDate)
    }

    @Test
    fun `契約 202612 在 2026-12-11 星期五不因結算觸發`() = runTest {
        env.rebalanceRecords.add(baseline(1_070_000L))
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L, contractMonth = "202612")
        env.clock.today = LocalDate(2026, 12, 11)

        assertEquals(CheckpointStatus.NotReached, overview().checkpoint.status)
    }

    @Test
    fun `有多筆再平衡紀錄時以最新一筆的基礎起算`() = runTest {
        env.rebalanceRecords.add(baseline(500_000L, LocalDate(2026, 10, 1)))
        env.rebalanceRecords.add(baseline(1_070_000L, LocalDate(2026, 11, 2)))
        env.setBaseValue(1_100_000L)

        val result = overview()

        assertEquals(CheckpointStatus.NotReached, result.checkpoint.status)
        assertEquals(1_070_000L, result.latestRebalance?.weightedBaseValue)
    }

    // ---------- 10.3 建議口數接上檢查點 ----------

    @Test
    fun `到檢查點且比例低於區間時顯示建議口數 3 口 加 1 口`() = runTest {
        env.rebalanceRecords.add(baseline(900_000L)) // 900,000 → 1,070,000，變動超過 10%
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 2L)
        env.setManualPrice(10_250L)

        val target = overview().targetLots

        assertNotNull(target)
        assertEquals(3L, target!!.targetLots)
        assertEquals(1L, target.lotsDiff)
        assertEquals(BigDecimal("28.74"), HedgeDisplayRounding.ratioToPercent(target.ratioAfter, decimals = 2))
    }

    @Test
    fun `到檢查點但比例在區間內時不給建議口數`() = runTest {
        env.rebalanceRecords.add(baseline(900_000L))
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L)
        env.setManualPrice(10_250L)

        val result = overview()

        assertTrue(result.checkpoint.status is CheckpointStatus.Reached)
        assertEquals(HedgeBandStatus.IN_BAND, result.ratio.status)
        assertNull(result.targetLots)
    }

    @Test
    fun `未到檢查點時即使比例在區間外也不給建議口數`() = runTest {
        env.rebalanceRecords.add(baseline(1_070_000L))
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 2L)
        env.setManualPrice(10_250L)

        val result = overview()

        assertEquals(CheckpointStatus.NotReached, result.checkpoint.status)
        assertEquals(HedgeBandStatus.BELOW, result.ratio.status)
        assertNull(result.targetLots)
    }

    @Test
    fun `多種契約的空單並存時不給建議口數`() = runTest {
        env.rebalanceRecords.add(baseline(900_000L))
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 1L)
        env.setManualPrice(10_250L)
        env.addOpenPosition(lots = 1L, contractCode = "TMF", openPriceTimes100 = 440_000L)

        val result = overview()

        assertTrue(result.hasMultipleContracts)
        assertNull(result.targetLots)
    }

    @Test
    fun `沒有任何空單時用預設契約 SRF 與 0050 報價算建議口數`() = runTest {
        env.rebalanceRecords.add(baseline(900_000L))
        env.setBaseValue(1_070_000L)
        env.spot.quotePrices.value = mapOf("0050" to BigDecimal("102.50"))

        val target = overview().targetLots

        assertEquals(3L, target?.targetLots)
        assertEquals(3L, target?.lotsDiff)
    }

    // ---------- 10.5 維持率 ----------

    @Test
    fun `最新維持率紀錄 權益 95000 原始保證金 30000 正常 可出金 5000`() = runTest {
        env.marginRecords.add(MarginRecord(date = LocalDate(2026, 11, 9), equity = 59_999L, originalMarginTotal = 30_000L))
        env.marginRecords.add(MarginRecord(date = LocalDate(2026, 11, 16), equity = 95_000L, originalMarginTotal = 30_000L))

        val result = overview()

        assertEquals(LocalDate(2026, 11, 16), result.latestMargin?.date)
        assertEquals(BigDecimal("316.67"), result.maintenance?.ratioPct)
        assertEquals(MaintenanceStatus.OK, result.maintenance?.status)
        assertEquals(5_000L, result.maintenance?.withdrawable)
    }

    @Test
    fun `最新維持率紀錄 權益 59999 原始保證金 30000 必補`() = runTest {
        env.marginRecords.add(MarginRecord(date = LocalDate(2026, 11, 16), equity = 59_999L, originalMarginTotal = 30_000L))

        assertEquals(MaintenanceStatus.MUST_TOP_UP, overview().maintenance?.status)
    }

    @Test
    fun `維持率基準改成 250 趴後 權益 75000 從低於基準變成正常`() = runTest {
        env.marginRecords.add(MarginRecord(date = LocalDate(2026, 11, 16), equity = 75_000L, originalMarginTotal = 30_000L))
        assertEquals(MaintenanceStatus.BELOW_BASE, overview().maintenance?.status)

        UpdateHedgeRulesUseCase(env.rules, env.ratioPresets, env.withdrawPresets)(env.rules.rules.value.copy(maintenanceBasePct = 250L))

        assertEquals(MaintenanceStatus.OK, overview().maintenance?.status)
    }

    @Test
    fun `原始保證金合計預設帶入口數乘每口原始保證金`() = runTest {
        val srf = env.specs.specs.value.first { it.code == "SRF" }
        env.specs.upsert(srf.copy(originalMarginPerLot = 10_000L))
        env.addOpenPosition(lots = 3L)

        assertEquals(30_000L, overview().defaultOriginalMarginTotal)
    }

    @Test
    fun `每口原始保證金還是 0 時原始保證金合計不帶入`() = runTest {
        env.addOpenPosition(lots = 3L)

        assertNull(overview().defaultOriginalMarginTotal)
    }

    @Test
    fun `空單只有 SRF 時 另一個契約的多單不影響建議口數`() = runTest {
        env.rebalanceRecords.add(baseline(900_000L))
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L)
        env.setManualPrice(10_250L)
        // 鎖利用的 TMF 多單：名目 1 × 4,000 × 10 = 40,000，淨空單 307,500 − 40,000 = 267,500 → 25.0%
        env.addOpenPosition(lots = 1L, side = FuturesSide.LONG, contractCode = "TMF", openPriceTimes100 = 400_000L)
        env.setManualPrice(400_000L, contractCode = "TMF")
        env.rules.rules.value = env.rules.rules.value.copy(lowerBandBp = 2600L)

        val result = overview()

        assertFalse(result.hasMultipleContracts)
        assertEquals(HedgeBandStatus.BELOW, result.ratio.status)
        assertNotNull(result.targetLots)
    }

    // ---------- 雜項 20：鎖利多單是別的契約 ----------

    @Test
    fun `案例 A 多 1 口 TMF 名目 220000 時 口數 3 建議 SRF 5 口 調整後 27_34`() = runTest {
        env.rebalanceRecords.add(baseline(900_000L))
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L)
        env.setManualPrice(10_250L)
        // TMF 22,000 點 × 10 = 220,000；淨空單 307,500 − 220,000 = 87,500 → 8.18%
        env.addOpenPosition(lots = 1L, side = FuturesSide.LONG, contractCode = "TMF", openPriceTimes100 = 2_200_000L)
        env.setManualPrice(2_200_000L, contractCode = "TMF")

        val result = overview()

        assertEquals(87_500L, result.notional.net)
        assertEquals(3L, result.netShortLots)
        assertEquals(listOf(ContractLots("TMF", 1L, 220_000L)), result.unmatchedLongs)
        assertEquals("SRF", result.referenceContractCode)
        val target = result.targetLots!!
        assertEquals(5L, target.targetLots)
        assertEquals(2L, target.lotsDiff)
        assertEquals(2_734L, HedgeDisplayRounding.ratioToBp(target.ratioAfter))
    }

    @Test
    fun `案例 B 多 1 口 TMF 名目 40000 時 建議 SRF 4 口 調整後 34_58`() = runTest {
        env.rebalanceRecords.add(baseline(900_000L))
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L)
        env.setManualPrice(10_250L)
        env.addOpenPosition(lots = 1L, side = FuturesSide.LONG, contractCode = "TMF", openPriceTimes100 = 400_000L)
        env.setManualPrice(400_000L, contractCode = "TMF")
        env.rules.rules.value = env.rules.rules.value.copy(lowerBandBp = 2600L)

        val result = overview()

        assertEquals(3L, result.netShortLots)
        val target = result.targetLots!!
        assertEquals(4L, target.targetLots)
        assertEquals(1L, target.lotsDiff)
        assertEquals(3_458L, HedgeDisplayRounding.ratioToBp(target.ratioAfter))
    }

    @Test
    fun `空小台 2 口 多 SRF 3 口 口數是 2 不是 0`() = runTest {
        env.setBaseValue(8_000_000L)
        // 小台 22,000 點 × 50 = 每口 1,100,000
        env.addOpenPosition(lots = 2L, contractCode = "MTX", openPriceTimes100 = 2_200_000L)
        env.setManualPrice(2_200_000L, contractCode = "MTX")
        env.addOpenPosition(lots = 3L, side = FuturesSide.LONG)
        env.setManualPrice(10_250L)

        val result = overview()

        assertEquals(1_892_500L, result.notional.net)
        assertEquals(2L, result.netShortLots)
        assertEquals(listOf(ContractLots("SRF", 3L, 307_500L)), result.unmatchedLongs)
        assertFalse(result.hasMultipleContracts)
    }

    // ---------- 雜項 21：已過結算日仍未平倉 ----------

    @Test
    fun `已過結算日仍未平倉的部位列出 但照樣計入名目`() = runTest {
        env.clock.today = LocalDate(2026, 11, 19) // 202611 的預估結算日是 11/18
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 1L, contractMonth = "202611")
        env.setManualPrice(10_250L, contractMonth = "202611")
        env.addOpenPosition(lots = 2L, contractMonth = "202612")
        env.setManualPrice(10_250L)

        val result = overview()

        assertEquals(listOf("202611"), result.expiredOpenPositions.map { it.contractMonth })
        assertEquals(307_500L, result.notional.net) // 不排除，只提示
        assertEquals(3L, result.netShortLots)
    }

    @Test
    fun `結算日當天不列為過期`() = runTest {
        env.clock.today = LocalDate(2026, 11, 18)
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 1L, contractMonth = "202611")
        env.setManualPrice(10_250L, contractMonth = "202611")

        assertTrue(overview().expiredOpenPositions.isEmpty())
    }

    // ---------- 雜項 23：多契約候選組合 ----------

    @Test
    fun `到檢查點且在區間外時列出候選組合 依總口數排序`() = runTest {
        env.rebalanceRecords.add(baseline(900_000L))
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L)
        env.setManualPrice(10_250L)
        // 鎖利 TMF 多單：手上只有多單的契約也用它的現價（每口 220,000）
        env.addOpenPosition(lots = 1L, side = FuturesSide.LONG, contractCode = "TMF", openPriceTimes100 = 2_200_000L)
        env.setManualPrice(2_200_000L, contractCode = "TMF")

        val result = overview()

        // 目前 87,500（8.18%）；+1 微台 → 307,500（28.74%）、+2 SRF → 292,500（27.34%）
        assertEquals(listOf(ComboLeg("TMF", 1L)), result.combos[0].legs)
        assertEquals(2_874L, HedgeDisplayRounding.ratioToBp(result.combos[0].ratioAfter))
        assertEquals(listOf(ComboLeg("SRF", 2L)), result.combos[1].legs)
        // 大台、小台沒有部位也沒有近月價格，不列入
        assertEquals(listOf("SRF", "TMF"), result.comboContracts.map { it.contractCode }.sorted())
    }

    @Test
    fun `未到檢查點時不算候選組合`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 1L)
        env.setManualPrice(10_250L)

        assertTrue(overview().combos.isEmpty())
    }

    @Test
    fun `沒有部位的契約用近月價格參與組合`() = runTest {
        env.rebalanceRecords.add(baseline(900_000L))
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 2L)
        env.setManualPrice(10_250L)
        env.futuresQuotes.saveAll(
            listOf(
                FuturesQuote("TMF", "202612", 2_200_000L, true, LocalDate(2026, 11, 13), Instant.parse("2026-11-14T01:00:00Z"))
            )
        )

        val tmf = overview().comboContracts.single { it.contractCode == "TMF" }

        assertEquals(ComboPriceSource.NEAR_MONTH, tmf.priceSource)
        assertEquals("202612", tmf.priceMonth)
    }
}
