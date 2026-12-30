package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.fake.FakeSwingAccountSource
import com.example.stock.core.domain.swing.fake.FakeSwingClock
import com.example.stock.core.domain.swing.fake.FakeSwingRepository
import com.example.stock.core.domain.swing.fake.SwingTestData
import com.example.stock.core.domain.swing.fake.SwingTestData.Q3
import com.example.stock.core.domain.swing.fake.SwingTestData.Q4
import com.example.stock.core.domain.swing.fake.SwingTestData.SWING_ID
import com.example.stock.core.domain.swing.model.SwingAccountOpening
import com.example.stock.core.domain.swing.model.SwingAccountValues
import com.example.stock.core.domain.swing.model.SwingCashFlow
import com.example.stock.core.domain.swing.model.SwingCashFlowType
import com.example.stock.core.domain.swing.model.SwingSettings
import com.example.stock.core.domain.swing.model.SwingWithdrawalMark
import com.example.stock.core.domain.swing.model.SwingWithdrawalWarning
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ObserveSwingOverviewUseCaseTest {

    private val repository = FakeSwingRepository()
    private val source = FakeSwingAccountSource()
    private val clock = FakeSwingClock(LocalDate(2026, 12, 5))
    private val observe = ObserveSwingOverviewUseCase(repository, source, clock, AssignLegacySwingRecordsUseCase(repository, source))
    private val observeDue = ObserveDueSwingQuartersUseCase(repository, source, clock, AssignLegacySwingRecordsUseCase(repository, source))

    @Before
    fun setUp() {
        repository.settings.value = SwingSettings(swingAccountId = SWING_ID)
        source.accounts.value = listOf(SwingTestData.swingAccount)
        source.currentValues.value = mapOf(SWING_ID to SwingAccountValues(LocalDate(2026, 12, 5), cash = 50_000L, holdings = 250_000L))
        source.cashFlows.value = mapOf(
            SWING_ID to listOf(
                SwingCashFlow(1, LocalDate(2026, 10, 1), SwingCashFlowType.DEPOSIT, 800L),
                SwingCashFlow(3, LocalDate(2026, 10, 3), SwingCashFlowType.WITHDRAW, 724L)
            )
        )
    }

    private suspend fun withQ3() {
        repository.saveSettlement(SwingTestData.q3Settlement)
        repository.addWithdrawalMark(SwingWithdrawalMark(3L, SWING_ID, Q3))
    }

    @Test
    fun `很久以前就有的帳戶還沒有結算紀錄時要先補登 沒有即時試算也不詢問`() = runTest {
        source.openings.value = mapOf(SWING_ID to SwingAccountOpening(LocalDate(2025, 1, 5), 0L))

        val overview = observe().first()

        assertTrue(overview.needsFirstSettlement)
        assertNull(overview.currentPreview)
        assertTrue(overview.dueQuarters.isEmpty())
    }

    @Test
    fun `歷史列出 Q3 的計算結果與 0050 報酬率`() = runTest {
        withQ3()

        val row = observe().first().history.single()

        assertEquals(437_121L, row.result.retained)
        assertEquals(7_852L, row.result.remainingDebt)
        assertEquals(279L, row.benchmarkReturnBp)
        assertNull(row.withdrawalWarning)
        assertTrue(row.isLast)
    }

    @Test
    fun `Q4 即時試算接上 Q3 並用目前的現金與市值`() = runTest {
        withQ3()

        val preview = observe().first().currentPreview!!

        assertEquals(Q4, preview.quarter)
        assertEquals(437_121L, preview.input.startBase)
        assertEquals(7_852L, preview.input.carriedDebt)
        // Q3 的分紅提領已標記，不算
        assertEquals(800L, preview.input.newCapital)
        assertEquals(300_000L, preview.result.settlementBase)
    }

    @Test
    fun `核心刪掉分紅提領出金時顯示警告`() = runTest {
        withQ3()
        source.deleteTransaction(3L)

        assertEquals(SwingWithdrawalWarning.DELETED, observe().first().history.single().withdrawalWarning)
    }

    @Test
    fun `分紅提領出金金額被改掉時顯示警告`() = runTest {
        withQ3()
        source.cashFlows.value = mapOf(SWING_ID to listOf(SwingCashFlow(3, LocalDate(2026, 10, 3), SwingCashFlowType.WITHDRAW, 700L)))

        assertEquals(SwingWithdrawalWarning.AMOUNT_MISMATCH, observe().first().history.single().withdrawalWarning)
    }

    @Test
    fun `季結束後列出到期的季 不再顯示即時試算`() = runTest {
        withQ3()
        clock.date = LocalDate(2027, 1, 1)

        val overview = observe().first()

        assertEquals(listOf(Q4), overview.dueQuarters)
        assertNull(overview.currentPreview)
    }

    @Test
    fun `到期詢問只在目前帳戶是波段帳戶時出現`() = runTest {
        withQ3()
        clock.date = LocalDate(2027, 1, 1)

        assertEquals(listOf(Q4), observeDue(SWING_ID).first().quarters)
        assertTrue(observeDue(1L).first().quarters.isEmpty())
    }

    @Test
    fun `沒選波段帳戶時沒有帳戶與試算`() = runTest {
        withQ3()
        repository.settings.value = SwingSettings()

        val overview = observe().first()

        assertNull(overview.account)
        assertNull(overview.currentPreview)
        assertEquals(1, overview.history.size)
    }
}
