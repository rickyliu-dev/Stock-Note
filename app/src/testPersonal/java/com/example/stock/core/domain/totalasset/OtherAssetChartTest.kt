package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtRepository
import com.example.stock.core.domain.hedge.fake.FakeFuturesCashTransferRepository
import com.example.stock.core.domain.hedge.fake.FakeHedgeClock
import com.example.stock.core.domain.hedge.fake.FakeOptionSpreadRepository
import com.example.stock.core.domain.hedge.fake.FakeSpotHoldingsSource
import com.example.stock.core.domain.hedge.model.SpotAccount
import com.example.stock.core.domain.totalasset.report.MonthlyAssetReport
import com.example.stock.core.domain.totalasset.report.ObserveMonthlyAssetReportsUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 其他資產在區間漲跌、淨值目標和月報裡的樣子（2026-12-24）。數字都是編的：
 * 11/28 手動補（總數已經包含全部資產），12/18 起 App 自動記，自動記的不含美股 300,000。
 */
class OtherAssetChartTest {

    private fun day(d: Int, month: Int = 12) = LocalDate(2026, month, d)

    private fun auto(d: Int, stock: Long, cash: Long = 0L) =
        TotalAssetSnapshot(day(d), futuresEquity = 0L, cash = cash, stockValue = stock, debt = 200_000L)

    private val manual = TotalAssetManualEntry(day(28, 11), total = 1_300_000L, debt = 200_000L)

    private fun stock(values: List<OtherAssetValue> = listOf(OtherAssetValue(day(18), 300_000L)), end: LocalDate? = null) =
        OtherAsset(id = 1, name = "美股", createdOn = day(24), endDate = end, values = values)

    private class Result(val raw: Long, val adjusted: Long, val rawPercents: List<Double>, val adjustedPercents: List<Double>)

    private fun chart(
        recorded: List<TotalAssetSnapshot>,
        assets: List<OtherAsset>,
        value: TotalAssetChartValue,
        manualEntries: List<TotalAssetManualEntry> = listOf(manual),
        accountFlows: List<TotalAssetFlow> = emptyList()
    ): Result {
        val points = TotalAssetHistory.merge(OtherAssetCalculator.fill(recorded, assets), manualEntries)
        val removals = OtherAssetCalculator.removals(assets)
        val flows = TotalAssetReturnCalculator.selectFlows(accountFlows, emptyList(), setOf(1L), assets)
        val adjusted = TotalAssetReturnCalculator.adjust(points, flows, value, removals)
        return Result(
            raw = TotalAssetChartCalculator.periodChange(points, value, removals)!!.change,
            adjusted = adjusted.change!!.gain,
            rawPercents = TotalAssetChartCalculator.percentSeries(points, value, removals),
            adjustedPercents = adjusted.percents
        )
    }

    private fun assertFlat(result: Result) {
        assertEquals(0L, result.raw)
        assertEquals(0L, result.adjusted)
        (result.rawPercents + result.adjustedPercents).forEach { assertEquals(0.0, it, 1e-9) }
    }

    private val flatDays = listOf(auto(18, 1_000_000L), auto(23, 1_000_000L), auto(24, 1_000_000L))

    @Test
    fun `從第一筆自動紀錄開始算：手動日接到自動日不會往下掉`() {
        TotalAssetChartValue.entries.forEach { value -> assertFlat(chart(flatDays, listOf(stock()), value)) }
    }

    @Test
    fun `區間只有自動紀錄時，新增也不會變成上漲`() {
        TotalAssetChartValue.entries.forEach { value ->
            assertFlat(chart(flatDays, listOf(stock()), value, manualEntries = emptyList()))
        }
    }

    @Test
    fun `手動填的日子照填的，不再加其他資產`() {
        val covering = TotalAssetManualEntry(day(23), total = 1_300_000L, debt = 200_000L)
        TotalAssetChartValue.entries.forEach { value ->
            assertFlat(chart(flatDays, listOf(stock()), value, manualEntries = listOf(manual, covering)))
        }
    }

    @Test
    fun `改金額是真的漲跌`() {
        val asset = stock(listOf(OtherAssetValue(day(18), 300_000L), OtherAssetValue(day(24), 330_000L)))
        TotalAssetChartValue.entries.forEach { value ->
            val result = chart(flatDays, listOf(asset), value)
            assertEquals(30_000L, result.raw)
            assertEquals(30_000L, result.adjusted)
        }
    }

    @Test
    fun `刪除那天不算虧損，從手動日或自動日看都一樣`() {
        val deleted = stock(end = day(24))
        TotalAssetChartValue.entries.forEach { value ->
            assertFlat(chart(flatDays, listOf(deleted), value))
            assertFlat(chart(flatDays, listOf(deleted), value, manualEntries = emptyList()))
            // 刪除日的前一筆就是手動紀錄
            assertFlat(chart(flatDays, listOf(deleted), value, listOf(TotalAssetManualEntry(day(23), 1_300_000L, 200_000L))))
        }
    }

    @Test
    fun `刪除後過去的合計不變，當天起少掉`() {
        val filled = OtherAssetCalculator.fill(flatDays, listOf(stock(end = day(24))))
        assertEquals(listOf(1_300_000L, 1_300_000L, 1_000_000L), filled.map { it.total })
    }

    @Test
    fun `漲過再刪，賺的那段還在`() {
        val asset = stock(listOf(OtherAssetValue(day(18), 300_000L), OtherAssetValue(day(23), 330_000L)), end = day(24))
        TotalAssetChartValue.entries.forEach { value ->
            val result = chart(flatDays, listOf(asset), value)
            assertEquals(30_000L, result.raw)
            assertEquals(30_000L, result.adjusted)
        }
    }

    @Test
    fun `賣掉存進有記的帳戶：改成 0 再刪，扣不扣出入金都剛好抵掉`() {
        val moved = listOf(auto(18, 1_000_000L), auto(23, 1_000_000L), auto(24, 1_000_000L, cash = 300_000L))
        val asset = stock(listOf(OtherAssetValue(day(18), 300_000L), OtherAssetValue(day(24), 0L)), end = day(24))
        val deposit = listOf(TotalAssetFlow(day(24), 300_000L, TotalAssetFlowKind.CASH, accountId = 1L))
        TotalAssetChartValue.entries.forEach { value ->
            assertFlat(chart(moved, listOf(asset), value, accountFlows = deposit))
            // 只改成 0、還沒刪也一樣
            assertFlat(chart(moved, listOf(asset.copy(endDate = null)), value, accountFlows = deposit))
        }
    }

    @Test
    fun `賣掉存進帳戶但直接刪：扣掉出入金抵掉，不扣時入金照樣算成上漲`() {
        val moved = listOf(auto(18, 1_000_000L), auto(23, 1_000_000L), auto(24, 1_000_000L, cash = 300_000L))
        val deposit = listOf(TotalAssetFlow(day(24), 300_000L, TotalAssetFlowKind.CASH, accountId = 1L))
        val result = chart(moved, listOf(stock(end = day(24))), TotalAssetChartValue.ASSET, accountFlows = deposit)
        assertEquals(300_000L, result.raw)
        assertEquals(0L, result.adjusted)
    }

    /** 生活費 300,000 → 280,000（24 日），20,000 轉進有記的帳戶 */
    private val living = stock(listOf(OtherAssetValue(day(18), 300_000L), OtherAssetValue(day(24), 280_000L))).copy(isCash = true)

    @Test
    fun `現金項目轉一部分進有記的帳戶：扣不扣出入金都剛好抵掉`() {
        val moved = listOf(auto(18, 1_000_000L), auto(23, 1_000_000L), auto(24, 1_000_000L, cash = 20_000L))
        val deposit = listOf(TotalAssetFlow(day(24), 20_000L, TotalAssetFlowKind.CASH, accountId = 1L))
        TotalAssetChartValue.entries.forEach { value ->
            assertFlat(chart(moved, listOf(living), value, accountFlows = deposit))
            assertFlat(chart(moved, listOf(living), value, manualEntries = emptyList(), accountFlows = deposit))
        }
        // 沒勾的話，扣掉出入金會把轉走的當成賠
        val unticked = chart(moved, listOf(living.copy(isCash = false)), TotalAssetChartValue.ASSET, accountFlows = deposit)
        assertEquals(-20_000L, unticked.adjusted)
    }

    @Test
    fun `現金項目領薪水、花掉：不扣時照實顯示，扣掉出入金不算賺賠`() {
        TotalAssetChartValue.entries.forEach { value ->
            listOf(350_000L, 280_000L).forEach { amount ->
                val asset = living.copy(values = listOf(OtherAssetValue(day(18), 300_000L), OtherAssetValue(day(24), amount)))
                val result = chart(flatDays, listOf(asset), value)
                assertEquals(amount - 300_000L, result.raw)
                assertEquals(0L, result.adjusted)
                result.adjustedPercents.forEach { assertEquals(0.0, it, 1e-9) }
            }
        }
    }

    @Test
    fun `現金項目刪除也不算虧損`() {
        val deleted = living.copy(values = living.values.take(1), endDate = day(24))
        TotalAssetChartValue.entries.forEach { value -> assertFlat(chart(flatDays, listOf(deleted), value)) }
    }

    @Test
    fun `改「這是現金」不影響每天的合計`() {
        assertEquals(
            OtherAssetCalculator.fill(flatDays, listOf(living)),
            OtherAssetCalculator.fill(flatDays, listOf(living.copy(isCash = false)))
        )
    }

    @Test
    fun `月報：現金項目的增減算出入金，轉進有記的帳戶兩邊抵掉`() = runTest {
        val spent = december(living, emptyList())
        assertEquals(-20_000L, spent.netChange)
        assertEquals(-20_000L, spent.netFlow)
        assertEquals(0L, spent.netChangeExcludingFlows)

        val moved = december(
            living,
            emptyList(),
            recorded = listOf(auto(18, 1_000_000L), auto(23, 1_000_000L), auto(24, 1_000_000L, cash = 20_000L)),
            flows = listOf(TotalAssetFlow(day(24), 20_000L, TotalAssetFlowKind.CASH, accountId = 1L))
        )
        assertEquals(0L, moved.netChange)
        assertEquals(0L, moved.netFlow)
        assertEquals(0L, moved.netChangeExcludingFlows)
    }

    @Test
    fun `開始日選得比較晚：不扣時算上漲，扣掉出入金時當成錢放進來`() {
        val late = stock(listOf(OtherAssetValue(day(24), 300_000L)))
        val result = chart(flatDays, listOf(late), TotalAssetChartValue.ASSET, manualEntries = emptyList())
        assertEquals(300_000L, result.raw)
        assertEquals(0L, result.adjusted)
    }

    @Test
    fun `第一天淨值不是正的，畫金額時刪除也不會往下掉`() {
        val points = OtherAssetCalculator.fill(listOf(auto(18, -400_000L), auto(24, -400_000L)), listOf(stock(end = day(24))))
        val removals = OtherAssetCalculator.removals(listOf(stock(end = day(24))))
        assertEquals(emptyList<Double>(), TotalAssetChartCalculator.percentSeries(points, TotalAssetChartValue.NET, removals))
        assertEquals(
            listOf(-300_000L, -300_000L),
            TotalAssetChartCalculator.comparableValues(points, TotalAssetChartValue.NET, removals)
        )
    }

    @Test
    fun `淨值目標的速度不把刪除當成變少`() {
        val old = TotalAssetManualEntry(day(1, 9), total = 1_300_000L, debt = 200_000L)
        val assets = listOf(stock(end = day(24)))
        val points = TotalAssetHistory.merge(OtherAssetCalculator.fill(flatDays, assets), listOf(old))
        val progress = NetWorthGoalCalculator.progress(10_000_000L, points, OtherAssetCalculator.removals(assets))!!
        assertEquals(800_000L, progress.current)
        assertEquals(0L, progress.pace!!.monthlyGain)
        assertNull(progress.pace!!.projectedDate)
    }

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

    private class FakeFlows(private val flows: List<TotalAssetFlow>) : TotalAssetFlowSource {
        override fun observeAccountFlows(): Flow<List<TotalAssetFlow>> = flowOf(flows)
    }

    private suspend fun december(
        asset: OtherAsset,
        manualEntries: List<TotalAssetManualEntry>,
        recorded: List<TotalAssetSnapshot> = flatDays,
        flows: List<TotalAssetFlow> = emptyList()
    ): MonthlyAssetReport =
        ObserveMonthlyAssetReportsUseCase(
            repository = FakeTotalAssets(recorded, manualEntries),
            spotHoldingsSource = FakeSpotHoldingsSource().apply {
                accounts.value = listOf(SpotAccount(id = 1L, name = "測試", currency = "TWD", cashManagementEnabled = true))
            },
            debtRepository = NoDebts,
            futuresCashTransferRepository = FakeFuturesCashTransferRepository(),
            totalAssetFlowSource = FakeFlows(flows),
            optionSpreadRepository = FakeOptionSpreadRepository(),
            otherAssetRepository = FakeOtherAssetRepository(listOf(asset)),
            clock = FakeHedgeClock(day(24))
        )().first().first()

    @Test
    fun `月報：上個月底是手動的，新增和刪除都不算漲跌`() = runTest {
        listOf(stock(), stock(end = day(24))).forEach { asset ->
            val report = december(asset, listOf(manual))
            assertEquals(1_100_000L, report.start.net)
            assertEquals(0L, report.netChange)
            assertEquals(0L, report.netChangeExcludingFlows)
            assertEquals(0L, report.assetChange)
        }
    }

    @Test
    fun `月報：組成多一項其他資產，加起來等於資產合計的變化`() = runTest {
        val changed = stock(listOf(OtherAssetValue(day(18), 300_000L), OtherAssetValue(day(24), 330_000L)))
        val report = december(changed, emptyList())
        assertEquals(30_000L, report.netChange)
        assertEquals(30_000L, report.otherAssetsChange)
        assertEquals(report.assetChange, report.stockChange + report.cashChange + report.futuresChange + report.otherAssetsChange)

        val deleted = december(stock(end = day(24)), emptyList())
        assertEquals(0L, deleted.netChange)
        assertEquals(0L, deleted.otherAssetsChange)
        assertEquals(300_000L, deleted.otherAssetsRemoved)
    }
}
