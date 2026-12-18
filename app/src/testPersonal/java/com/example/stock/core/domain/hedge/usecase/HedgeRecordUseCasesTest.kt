package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.HedgeDisplayRounding
import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.CheckpointStatus
import com.example.stock.core.domain.hedge.model.FuturesSide
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.RebalanceReason
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 規則參數、維持率、再平衡紀錄、週快照（卡 3-5） */
class HedgeRecordUseCasesTest {

    private val env = HedgeTestEnvironment()
    private val recordRebalance = RecordRebalanceUseCase(env.observeOverview, env.rebalanceRecords)
    private val saveSnapshot = SaveHedgeSnapshotUseCase(env.observeOverview, env.snapshots)
    private val addMarginRecord = AddMarginRecordUseCase(env.marginRecords, env.equityDrivers)
    private val updateRules = UpdateHedgeRulesUseCase(env.rules, env.ratioPresets, env.withdrawPresets)

    private suspend fun errorOf(block: suspend () -> Unit): Throwable? =
        try {
            block()
            null
        } catch (e: HedgeInputException) {
            e
        }

    // ---------- 再平衡 ----------

    @Test
    fun `記錄再平衡時寫入當下的避險基礎 淨空單名目 比例與口數`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L)
        env.setManualPrice(10_250L)
        env.clock.today = LocalDate(2026, 11, 16)

        recordRebalance(RebalanceReason.VALUE_MOVE, lotsBefore = 2L, note = " 第一次再平衡 ")

        val record = env.rebalanceRecords.records.value.single()
        assertEquals(LocalDate(2026, 11, 16), record.date)
        assertEquals(RebalanceReason.VALUE_MOVE, record.reason)
        assertEquals(1_070_000L, record.weightedBaseValue)
        assertEquals(307_500L, record.shortNotional)
        assertEquals(2L, record.lotsBefore)
        assertEquals(3L, record.lotsAfter)
        assertEquals(2_874L, record.ratioAfterBp) // 28.738…% → 2874 bp
        assertEquals(1_916L, record.ratioBeforeBp) // 2 口 = 205,000 → 19.158…% → 1916 bp
        assertEquals("第一次再平衡", record.note)
    }

    @Test
    fun `記錄再平衡後變動百分比以新的基礎重新從 0 起算`() = runTest {
        env.setBaseValue(1_070_000L)
        recordRebalance(RebalanceReason.INITIAL, lotsBefore = 0L)

        // 上漲超過 10%：到檢查點
        env.setBaseValue(1_200_000L)
        val before = env.observeOverview().first()
        assertEquals(CheckpointStatus.Reached(RebalanceReason.VALUE_MOVE), before.checkpoint.status)

        recordRebalance(RebalanceReason.VALUE_MOVE, lotsBefore = 0L)

        val after = env.observeOverview().first()
        assertEquals(CheckpointStatus.NotReached, after.checkpoint.status)
        assertEquals(BigDecimal("0.0"), HedgeDisplayRounding.ratioToPercent(after.checkpoint.baseChange!!))
        assertEquals(1_200_000L, after.latestRebalance?.weightedBaseValue)
    }

    @Test
    fun `結算週記錄再平衡後 之後幾天不再顯示結算檢查點`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L, contractMonth = "202612")
        env.setManualPrice(10_250L)
        env.clock.today = LocalDate(2026, 11, 2)
        recordRebalance(RebalanceReason.INITIAL, lotsBefore = 3L)

        // 結算週星期一：到檢查點
        env.clock.today = LocalDate(2026, 12, 14)
        assertEquals(CheckpointStatus.Reached(RebalanceReason.SETTLEMENT), env.observeOverview().first().checkpoint.status)

        recordRebalance(RebalanceReason.SETTLEMENT, lotsBefore = 3L)

        // 星期二、結算日當天：本週已處理
        for (day in listOf(15, 16)) {
            env.clock.today = LocalDate(2026, 12, day)
            val checkpoint = env.observeOverview().first().checkpoint
            assertEquals(CheckpointStatus.NotReached, checkpoint.status)
            assertTrue(checkpoint.settlementHandled)
        }
    }

    @Test
    fun `檢查後決定不動時調整前後的口數與比例相同`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L)
        env.setManualPrice(10_250L)

        recordRebalance(RebalanceReason.SETTLEMENT, lotsBefore = 3L)

        val record = env.rebalanceRecords.records.value.single()
        assertEquals(record.lotsBefore, record.lotsAfter)
        assertEquals(record.ratioAfterBp, record.ratioBeforeBp)
    }

    @Test
    fun `全部平掉後無法反推調整前的比例時記成 null 不亂填`() = runTest {
        env.setBaseValue(1_070_000L)

        recordRebalance(RebalanceReason.VALUE_MOVE, lotsBefore = 2L)

        val record = env.rebalanceRecords.records.value.single()
        assertEquals(0L, record.lotsAfter)
        assertNull(record.ratioBeforeBp)
    }

    @Test
    fun `鎖利多單是別的契約時 口數只記參考契約 調整前比例扣掉多單名目`() = runTest {
        // 雜項 20 案例 A：空 SRF 5 口（調整後）、多 TMF 1 口名目 220,000
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 5L)
        env.setManualPrice(10_250L)
        env.addOpenPosition(lots = 1L, side = FuturesSide.LONG, contractCode = "TMF", openPriceTimes100 = 2_200_000L)
        env.setManualPrice(2_200_000L, contractCode = "TMF")

        recordRebalance(RebalanceReason.VALUE_MOVE, lotsBefore = 3L, note = "")

        val record = env.rebalanceRecords.records.value.single()
        assertEquals(292_500L, record.shortNotional)
        assertEquals(5L, record.lotsAfter)
        assertEquals(2_734L, record.ratioAfterBp) // 292,500 ÷ 1,070,000
        assertEquals(818L, record.ratioBeforeBp) // (−220,000 + 3 × 102,500) ÷ 1,070,000 = 8.18%
    }

    @Test
    fun `沒有勾選任何避險標的時不能記錄再平衡`() = runTest {
        assertNotNull(errorOf { recordRebalance(RebalanceReason.INITIAL, lotsBefore = 0L) })
        assertTrue(env.rebalanceRecords.records.value.isEmpty())
    }

    // ---------- 快照 ----------

    @Test
    fun `儲存快照時寫入當天的避險基礎 名目 比例 口數與維持率`() = runTest {
        env.setBaseValue(1_070_000L)
        env.addOpenPosition(lots = 3L)
        env.setManualPrice(10_250L)
        addMarginRecord(LocalDate(2026, 11, 16), equity = 95_000L, originalMarginTotal = 30_000L)
        env.clock.today = LocalDate(2026, 11, 16)

        saveSnapshot()

        val snapshot = env.snapshots.snapshots.value.single()
        assertEquals(LocalDate(2026, 11, 16), snapshot.date)
        assertEquals(1_070_000L, snapshot.weightedBaseValue)
        assertEquals(307_500L, snapshot.shortNotional)
        assertEquals(2_874L, snapshot.ratioBp)
        assertEquals(3L, snapshot.shortLots)
        assertEquals(316L, snapshot.maintenancePct) // 316.67% 無條件捨去
    }

    @Test
    fun `同一天存兩次快照只有一筆 內容是後存的`() = runTest {
        env.setBaseValue(1_070_000L)
        saveSnapshot()

        env.setBaseValue(1_100_000L)
        saveSnapshot()

        val snapshots = env.snapshots.snapshots.value
        assertEquals(1, snapshots.size)
        assertEquals(1_100_000L, snapshots.single().weightedBaseValue)
    }

    @Test
    fun `不同天的快照各自一筆`() = runTest {
        env.setBaseValue(1_070_000L)
        env.clock.today = LocalDate(2026, 11, 9)
        saveSnapshot()
        env.clock.today = LocalDate(2026, 11, 16)
        saveSnapshot()

        assertEquals(2, env.snapshots.snapshots.value.size)
    }

    @Test
    fun `沒有維持率紀錄時快照的維持率是 null`() = runTest {
        env.setBaseValue(1_070_000L)

        saveSnapshot()

        assertNull(env.snapshots.snapshots.value.single().maintenancePct)
    }

    // ---------- 維持率紀錄 ----------

    @Test
    fun `原始保證金合計為 0 時不新增維持率紀錄`() = runTest {
        assertNotNull(errorOf { addMarginRecord(LocalDate(2026, 11, 16), equity = 95_000L, originalMarginTotal = 0L) })
        assertTrue(env.marginRecords.records.value.isEmpty())
    }

    // ---------- 規則驗證 ----------

    @Test
    fun `區間下限不小於目標時不儲存`() = runTest {
        assertNotNull(errorOf { updateRules(HedgeRules.DEFAULT.copy(lowerBandBp = 3000L)) })
        assertEquals(HedgeRules.DEFAULT, env.rules.rules.value)
    }

    @Test
    fun `目標不小於區間上限時不儲存`() = runTest {
        assertNotNull(errorOf { updateRules(HedgeRules.DEFAULT.copy(targetBp = 3500L)) })
        assertEquals(HedgeRules.DEFAULT, env.rules.rules.value)
    }

    @Test
    fun `觸發幅度為 0 時不儲存`() = runTest {
        assertNotNull(errorOf { updateRules(HedgeRules.DEFAULT.copy(rebalanceTriggerBp = 0L)) })
        assertEquals(HedgeRules.DEFAULT, env.rules.rules.value)
    }

    @Test
    fun `維持率下限不小於基準時不儲存`() = runTest {
        assertNotNull(errorOf { updateRules(HedgeRules.DEFAULT.copy(maintenanceFloorPct = 300L)) })
        assertEquals(HedgeRules.DEFAULT, env.rules.rules.value)
    }

    @Test
    fun `合法的規則會儲存`() = runTest {
        val changed = HedgeRules.DEFAULT.copy(lowerBandBp = 2000L, targetBp = 2500L, upperBandBp = 3000L)

        assertNull(errorOf { updateRules(changed) })
        assertEquals(changed, env.rules.rules.value)
    }

    // ---------- 雜項 25：維持率只保留最後一筆 ----------

    @Test
    fun `輸入本週維持率後只保留最後一筆 舊紀錄刪除`() = runTest {
        env.marginRecords.add(MarginRecord(date = LocalDate(2026, 11, 2), equity = 80_000L, originalMarginTotal = 26_100L))
        env.marginRecords.add(MarginRecord(date = LocalDate(2026, 11, 9), equity = 85_000L, originalMarginTotal = 26_100L))

        addMarginRecord(LocalDate(2026, 11, 16), equity = 95_000L, originalMarginTotal = 30_000L)

        val record = env.marginRecords.records.value.single()
        assertEquals(LocalDate(2026, 11, 16), record.date)
        assertEquals(95_000L, record.equity)
    }

    @Test
    fun `輸入不合法時舊紀錄不動`() = runTest {
        env.marginRecords.add(MarginRecord(date = LocalDate(2026, 11, 9), equity = 85_000L, originalMarginTotal = 26_100L))

        assertNotNull(errorOf { addMarginRecord(LocalDate(2026, 11, 16), equity = 95_000L, originalMarginTotal = 0L) })

        assertEquals(85_000L, env.marginRecords.records.value.single().equity)
    }
}
