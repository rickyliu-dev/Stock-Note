package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.fake.FakeSwingAccountSource
import com.example.stock.core.domain.swing.fake.FakeSwingClock
import com.example.stock.core.domain.swing.fake.FakeSwingRepository
import com.example.stock.core.domain.swing.fake.SwingTestData
import com.example.stock.core.domain.swing.fake.SwingTestData.Q3
import com.example.stock.core.domain.swing.fake.SwingTestData.Q4
import com.example.stock.core.domain.swing.fake.SwingTestData.SWING_ID
import com.example.stock.core.domain.swing.model.SwingAccount
import com.example.stock.core.domain.swing.model.SwingAccountOpening
import com.example.stock.core.domain.swing.model.SwingAccountValues
import com.example.stock.core.domain.swing.model.SwingCashFlow
import com.example.stock.core.domain.swing.model.SwingCashFlowType
import com.example.stock.core.domain.swing.model.SwingDebtRepayment
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingRecordOwner
import com.example.stock.core.domain.swing.model.SwingRecordOwner.UNASSIGNED
import com.example.stock.core.domain.swing.model.SwingSettings
import com.example.stock.core.domain.swing.model.SwingWithdrawalMark
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 更新前的紀錄沒有存帳戶：有證據才自動歸，沒有就問；不能因為現在選哪個帳戶就歸給它（2026-12-30） */
class AssignLegacySwingRecordsUseCaseTest {

    private val newId = 9L
    private val otherId = 5L
    private val repository = FakeSwingRepository()
    private val source = FakeSwingAccountSource()
    private val clock = FakeSwingClock(LocalDate(2027, 1, 5))
    private val assign = AssignLegacySwingRecordsUseCase(repository, source)
    private val observe = ObserveSwingOverviewUseCase(repository, source, clock, assign)
    private val observeDue = ObserveDueSwingQuartersUseCase(repository, source, clock, assign)
    private val prepare = PrepareSwingSettlementUseCase(repository, source, clock)

    @Before
    fun setUp() = runTest {
        source.accounts.value = listOf(
            SwingTestData.swingAccount,
            SwingAccount(otherId, "長期", "TWD", cashManagementEnabled = true),
            SwingAccount(newId, "新波段", "TWD", cashManagementEnabled = true)
        )
        source.openings.value = mapOf(
            SWING_ID to SwingAccountOpening(LocalDate(2026, 3, 2), 0L),
            otherId to SwingAccountOpening(LocalDate(2025, 1, 2), 0L),
            newId to SwingAccountOpening(LocalDate(2027, 1, 4), 0L)
        )
        repository.settings.value = SwingSettings(swingAccountId = SWING_ID)
        repository.saveSettlement(SwingTestData.q3Settlement.copy(accountId = UNASSIGNED))
    }

    private suspend fun withMark() {
        repository.addWithdrawalMark(SwingWithdrawalMark(3L, UNASSIGNED, Q3))
        source.cashFlows.value = mapOf(
            SWING_ID to listOf(SwingCashFlow(3, LocalDate(2026, 10, 3), SwingCashFlowType.WITHDRAW, 724L))
        )
    }

    @Test
    fun `更新前已經換到新帳戶 分紅提領在舊帳戶 就歸回舊帳戶`() = runTest {
        withMark()
        repository.settings.value = SwingSettings(swingAccountId = newId)

        val overview = observe().first()

        assertNull(overview.legacy)
        assertEquals(SWING_ID, repository.settlements.value.single().accountId)
        assertEquals(SWING_ID, repository.marks.value.single().accountId)
        // 只改帳戶，其他欄位都和原本一樣
        assertEquals(SwingTestData.q3Settlement, repository.settlements.value.single())
        // 目前看的是新帳戶，沒有接到舊的
        assertEquals(newId, overview.viewedAccountId)
        assertTrue(overview.history.isEmpty())
    }

    @Test
    fun `沒有記過提領 季末金額和某個帳戶的快照完全一樣也算證據`() = runTest {
        val input = SwingTestData.q3Input
        source.snapshots = mapOf(
            SWING_ID to listOf(SwingAccountValues(LocalDate(2026, 9, 30), input.endCash, input.endHoldings)),
            otherId to listOf(SwingAccountValues(LocalDate(2026, 9, 30), 1L, 2L))
        )
        repository.settings.value = SwingSettings()

        assign.assignIfProven()

        assertEquals(SWING_ID, repository.settlements.value.single().accountId)
    }

    @Test
    fun `沒有證據就不動 請使用者選 確認前不結算`() = runTest {
        val overview = observe().first()

        val legacy = overview.legacy!!
        assertEquals(UNASSIGNED, repository.settlements.value.single().accountId)
        assertEquals(listOf(Q3), legacy.quarters)
        // 1/4 才開的新帳戶不可能是原本的帳戶
        assertEquals(listOf(SWING_ID, otherId), legacy.candidates.map { it.id })
        assertEquals(SWING_ID, legacy.suggestedAccountId)
        // 先看得到舊紀錄，數字照舊
        assertEquals(437_121L, overview.history.single().result.retained)
        assertTrue(overview.dueQuarters.isEmpty())
        assertTrue(observeDue(SWING_ID).first().needsLegacyOwner)
        assertThrows(SwingInputException::class.java) { runBlocking { prepare(Q4) } }
    }

    @Test
    fun `更新前已經換到新帳戶又沒有證據 不先選新帳戶`() = runTest {
        repository.settings.value = SwingSettings(swingAccountId = newId)

        assertNull(observe().first().legacy!!.suggestedAccountId)
        assertEquals(UNASSIGNED, repository.settlements.value.single().accountId)
    }

    @Test
    fun `提領分散在兩個帳戶時不猜`() = runTest {
        withMark()
        repository.addDebtRepayment(
            SwingDebtRepayment(0L, UNASSIGNED, LocalDate(2026, 12, 1), 100L, 8L, createdCoreWithdrawal = true)
        )
        source.cashFlows.value += otherId to listOf(SwingCashFlow(8, LocalDate(2026, 12, 1), SwingCashFlowType.WITHDRAW, 100L))

        assertEquals(listOf(Q3), observe().first().legacy?.quarters)
    }

    @Test
    fun `使用者選了以後 接著結算下一季`() = runTest {
        assign(SWING_ID)

        val overview = observe().first()
        assertNull(overview.legacy)
        assertEquals(listOf(Q4), overview.dueQuarters)
        assertEquals(437_121L, prepare(Q4).input.startBase)
    }

    @Test
    fun `原本的帳戶刪掉了 只留著看 不接到現在的帳戶`() = runTest {
        repository.settings.value = SwingSettings(swingAccountId = newId)
        assign(SwingRecordOwner.DELETED)

        val overview = observe().first()

        assertNull(overview.legacy)
        assertEquals(listOf(newId, SwingRecordOwner.DELETED), overview.tabs.map { it.id })
        assertTrue(overview.history.isEmpty())
        assertThrows(SwingInputException::class.java) { runBlocking { assign(99L) } }
    }

    @Test
    fun `沒有舊紀錄時什麼都不做`() = runTest {
        repository.settlements.value = listOf(SwingTestData.q3Settlement)
        withMark()
        repository.marks.value = listOf(SwingWithdrawalMark(3L, SWING_ID, Q3))

        assign.assignIfProven()

        assertEquals(listOf(SwingTestData.q3Settlement), repository.settlements.value)
    }
}
