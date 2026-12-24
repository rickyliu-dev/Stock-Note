package com.example.stock.core.domain.totalasset.report

import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtRepository
import com.example.stock.core.domain.hedge.fake.FakeFuturesCashTransferRepository
import com.example.stock.core.domain.hedge.fake.FakeHedgeClock
import com.example.stock.core.domain.hedge.fake.FakeOptionSpreadRepository
import com.example.stock.core.domain.hedge.fake.FakeSpotHoldingsSource
import com.example.stock.core.domain.totalasset.DebtRecalculationDay
import com.example.stock.core.domain.totalasset.FakeOtherAssetRepository
import com.example.stock.core.domain.totalasset.TotalAssetFlow
import com.example.stock.core.domain.totalasset.TotalAssetFlowSource
import com.example.stock.core.domain.totalasset.TotalAssetManualEntry
import com.example.stock.core.domain.totalasset.TotalAssetRepository
import com.example.stock.core.domain.totalasset.TotalAssetSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 月報的資料來源（2026-12-23）：App 自動存的加上手動補的，同一天用手動那筆 */
class ObserveMonthlyAssetReportsUseCaseTest {

    private class FakeTotalAssets(
        private val recorded: List<TotalAssetSnapshot>,
        private val manual: List<TotalAssetManualEntry>
    ) : TotalAssetRepository {
        override fun observeSnapshots(): Flow<List<TotalAssetSnapshot>> = flowOf(recorded)
        override suspend fun save(snapshot: TotalAssetSnapshot) = Unit
        override suspend fun updateRecordedDebts(days: List<DebtRecalculationDay>) = Unit
        override fun observeManualEntries(): Flow<List<TotalAssetManualEntry>> = flowOf(manual)
        override suspend fun saveManualEntry(entry: TotalAssetManualEntry, previousDate: LocalDate?) = Unit
        override suspend fun deleteManualEntry(date: LocalDate) = Unit
        override fun observeSelectedAccountIds(): Flow<Set<Long>?> = flowOf(null)
        override suspend fun setSelectedAccountIds(ids: Set<Long>?) = Unit
    }

    private object NoDebts : DebtRepository {
        override fun observeAll(): Flow<List<DebtRecord>> = flowOf(emptyList())
        override suspend fun save(record: DebtRecord): Long = 0L
        override suspend fun delete(id: Long) = Unit
    }

    private object NoFlows : TotalAssetFlowSource {
        override fun observeAccountFlows(): Flow<List<TotalAssetFlow>> = flowOf(emptyList())
    }

    @Test
    fun `手動補的月份會出月報，同一天用手動那筆`() = runTest {
        val repository = FakeTotalAssets(
            recorded = listOf(
                TotalAssetSnapshot(LocalDate(2026, 11, 30), futuresEquity = 0L, cash = 0L, stockValue = 700_000L, debt = 0L),
                TotalAssetSnapshot(LocalDate(2026, 12, 18), futuresEquity = 0L, cash = 0L, stockValue = 860_000L, debt = 0L)
            ),
            manual = listOf(
                TotalAssetManualEntry(LocalDate(2026, 9, 30), total = 800_000L, debt = 100_000L),
                TotalAssetManualEntry(LocalDate(2026, 10, 31), total = 850_000L, debt = 100_000L),
                TotalAssetManualEntry(LocalDate(2026, 11, 30), total = 840_000L, debt = 0L)
            )
        )

        val reports = ObserveMonthlyAssetReportsUseCase(
            repository = repository,
            spotHoldingsSource = FakeSpotHoldingsSource(),
            debtRepository = NoDebts,
            futuresCashTransferRepository = FakeFuturesCashTransferRepository(),
            totalAssetFlowSource = NoFlows,
            optionSpreadRepository = FakeOptionSpreadRepository(),
            otherAssetRepository = FakeOtherAssetRepository(),
            clock = FakeHedgeClock(LocalDate(2026, 12, 19))
        )().first()

        assertEquals(listOf(12, 11, 10, 9), reports.map { it.month.month })
        val byMonth = reports.associateBy { it.month.month }
        assertEquals(50_000L, byMonth.getValue(10).netChange)
        assertEquals(840_000L, byMonth.getValue(11).end.total)
        assertEquals(20_000L, byMonth.getValue(12).netChange)
        assertTrue(byMonth.getValue(12).includesManual)
        assertFalse(byMonth.getValue(12).hasBreakdown)
    }
}
