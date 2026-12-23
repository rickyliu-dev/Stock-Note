package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.HedgeSnapshot
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.RebalanceReason
import com.example.stock.core.domain.hedge.model.RebalanceRecord
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** 規則、維持率、再平衡、快照四個 Repository 的 Entity 與業務模型轉換（HedgeDatabase v3 的表） */
class HedgeRecordRepositoryImplTest {

    @Test
    fun `hedge_rules 沒有資料列時回傳預設值`() = runTest {
        val dao = mockk<HedgeRulesDao>(relaxed = true)
        every { dao.observe() } returns flowOf(null)

        assertEquals(HedgeRules.DEFAULT, HedgeRulesRepositoryImpl(dao).observe().first())
    }

    @Test
    fun `規則第一次修改時寫入固定的那一列 id 等於 1`() = runTest {
        val dao = mockk<HedgeRulesDao>(relaxed = true)

        HedgeRulesRepositoryImpl(dao).save(HedgeRules.DEFAULT.copy(lowerBandBp = 2000L, defaultContractCode = "TMF"))

        coVerify(exactly = 1) {
            dao.upsert(
                HedgeRulesEntity(
                    id = 1L,
                    lowerBandBp = 2000L,
                    upperBandBp = 3500L,
                    targetBp = 3000L,
                    rebalanceTriggerBp = 1000L,
                    maintenanceFloorPct = 200L,
                    maintenanceBasePct = 300L,
                    defaultContractCode = "TMF"
                )
            )
        }
    }

    @Test
    fun `恢復預設時清掉資料列`() = runTest {
        val dao = mockk<HedgeRulesDao>(relaxed = true)

        HedgeRulesRepositoryImpl(dao).reset()

        coVerify(exactly = 1) { dao.clear() }
    }

    @Test
    fun `維持率紀錄的日期存成 ISO 字串 讀回來是同一天`() = runTest {
        val dao = mockk<MarginRecordDao>(relaxed = true)
        val entity = MarginRecordEntity(id = 0L, date = "2026-11-16", equity = 95_000L, originalMarginTotal = 30_000L, note = "")
        val record = MarginRecord(date = LocalDate(2026, 11, 16), equity = 95_000L, originalMarginTotal = 30_000L)
        every { dao.observeAll() } returns flowOf(listOf(entity))
        val repo = MarginRecordRepositoryImpl(dao)

        repo.add(record)

        coVerify(exactly = 1) { dao.insert(entity) }
        assertEquals(listOf(record), repo.observeAll().first())
    }

    @Test
    fun `維持率紀錄的出入金與價差 id 存成逗號分隔 沒有就是空字串`() = runTest {
        val dao = mockk<MarginRecordDao>(relaxed = true)
        val entity = MarginRecordEntity(
            date = "2026-12-23", equity = 90_000L, originalMarginTotal = 30_000L, note = "",
            netTransfersAtRecord = -500L, openSpreadIdsAtRecord = "", transferIdsAtRecord = "3,12"
        )
        val record = MarginRecord(
            date = LocalDate(2026, 12, 23), equity = 90_000L, originalMarginTotal = 30_000L,
            netTransfersAtRecord = -500L, openSpreadIdsAtRecord = emptySet(), transferIdsAtRecord = setOf(12L, 3L)
        )
        every { dao.observeAll() } returns flowOf(listOf(entity))
        val repo = MarginRecordRepositoryImpl(dao)

        repo.add(record)

        coVerify(exactly = 1) { dao.insert(entity) }
        assertEquals(listOf(record), repo.observeAll().first())
    }

    @Test
    fun `再平衡紀錄的原因與可為 null 的調整前比例來回轉換`() = runTest {
        val dao = mockk<RebalanceRecordDao>(relaxed = true)
        val entity = RebalanceRecordEntity(
            id = 0L,
            date = "2026-11-16",
            reason = "VALUE_MOVE",
            weightedBaseValue = 1_070_000L,
            shortNotional = 307_500L,
            lotsBefore = 2L,
            lotsAfter = 3L,
            ratioBeforeBp = null,
            ratioAfterBp = 2_874L,
            note = "第一次再平衡"
        )
        val record = RebalanceRecord(
            date = LocalDate(2026, 11, 16),
            reason = RebalanceReason.VALUE_MOVE,
            weightedBaseValue = 1_070_000L,
            shortNotional = 307_500L,
            lotsBefore = 2L,
            lotsAfter = 3L,
            ratioBeforeBp = null,
            ratioAfterBp = 2_874L,
            note = "第一次再平衡"
        )
        every { dao.observeAll() } returns flowOf(listOf(entity))
        val repo = RebalanceRecordRepositoryImpl(dao)

        repo.add(record)

        coVerify(exactly = 1) { dao.insert(entity) }
        assertEquals(listOf(record), repo.observeAll().first())
    }

    @Test
    fun `快照以日期為鍵寫入與刪除`() = runTest {
        val dao = mockk<HedgeSnapshotDao>(relaxed = true)
        val entity = HedgeSnapshotEntity(
            date = "2026-11-16",
            weightedBaseValue = 1_070_000L,
            shortNotional = 307_500L,
            ratioBp = 2_874L,
            shortLots = 3L,
            maintenancePct = null
        )
        val snapshot = HedgeSnapshot(
            date = LocalDate(2026, 11, 16),
            weightedBaseValue = 1_070_000L,
            shortNotional = 307_500L,
            ratioBp = 2_874L,
            shortLots = 3L,
            maintenancePct = null
        )
        every { dao.observeAll() } returns flowOf(listOf(entity))
        val repo = HedgeSnapshotRepositoryImpl(dao)

        repo.save(snapshot)
        repo.delete(LocalDate(2026, 11, 16))

        coVerify(exactly = 1) { dao.upsert(entity) }
        coVerify(exactly = 1) { dao.deleteByDate("2026-11-16") }
        assertEquals(listOf(snapshot), repo.observeAll().first())
    }
}
