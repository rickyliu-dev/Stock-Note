package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.calc.SwingSettlementCalculator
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
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingSettings
import com.example.stock.core.domain.swing.model.SwingSettlementCommand
import com.example.stock.core.domain.swing.model.SwingWithdrawalMark
import com.example.stock.core.domain.swing.model.ofAccount
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * 換波段帳戶（2026-12-30）：舊帳戶結算到 2026 Q4，2027/1/4 從舊帳戶轉 100,000 到新帳戶，
 * 新帳戶的第一季是 2027 Q1，從自己的錢算起，不接舊帳戶的期末金額和欠帳。數字都是編的。
 */
class SwingPerAccountTest {

    private val newId = 9L
    private val q1 = SwingQuarter(2027, 1)
    private val q2 = SwingQuarter(2027, 2)

    private val repository = FakeSwingRepository()
    private val source = FakeSwingAccountSource()
    private val clock = FakeSwingClock(LocalDate(2027, 1, 2))

    private val assignLegacy = AssignLegacySwingRecordsUseCase(repository, source)
    private val prepare = PrepareSwingSettlementUseCase(repository, source, clock)
    private val settle = SettleSwingQuarterUseCase(repository, source, clock)
    private val updateLast = UpdateLastSwingSettlementUseCase(repository)
    private val deleteLast = DeleteLastSwingSettlementUseCase(repository, source)
    private val repay = RecordSwingDebtRepaymentUseCase(repository, source, clock)
    private val deleteRepayment = DeleteSwingDebtRepaymentUseCase(repository, source)
    private val observe = ObserveSwingOverviewUseCase(repository, source, clock, assignLegacy)
    private val observeDue = ObserveDueSwingQuartersUseCase(repository, source, clock, assignLegacy)

    private fun flow(id: Long, date: LocalDate, type: SwingCashFlowType, amount: Long) = SwingCashFlow(id, date, type, amount)

    private fun select(accountId: Long?) {
        repository.settings.value = repository.settings.value.copy(swingAccountId = accountId)
    }

    private suspend fun settleDraft(quarter: SwingQuarter, withdrawn: Long? = null, recordWithdrawal: Boolean = true) {
        val draft = prepare(quarter)
        val input = if (withdrawn == null) draft.input else draft.input.copy(withdrawn = withdrawn)
        settle(SwingSettlementCommand(draft.accountId, quarter, input, null, null, recordWithdrawal))
    }

    @Before
    fun setUp() = runTest {
        repository.settings.value = SwingSettings(swingAccountId = SWING_ID)
        source.accounts.value = listOf(SwingTestData.swingAccount, SwingAccount(newId, "新波段", "TWD", cashManagementEnabled = true))
        source.openings.value = mapOf(
            SWING_ID to SwingAccountOpening(LocalDate(2026, 3, 2), 0L),
            newId to SwingAccountOpening(LocalDate(2027, 1, 4), 0L)
        )
        source.cashFlows.value = mapOf(
            SWING_ID to listOf(
                flow(3, LocalDate(2026, 10, 3), SwingCashFlowType.WITHDRAW, 724L),
                flow(10, LocalDate(2027, 1, 4), SwingCashFlowType.WITHDRAW, 100_000L)
            ),
            newId to listOf(flow(11, LocalDate(2027, 1, 4), SwingCashFlowType.DEPOSIT, 100_000L))
        )
        source.snapshots = mapOf(
            SWING_ID to listOf(
                SwingAccountValues(LocalDate(2026, 12, 31), cash = 200_000L, holdings = 250_000L),
                SwingAccountValues(LocalDate(2027, 3, 31), cash = 60_000L, holdings = 260_000L)
            ),
            newId to listOf(
                SwingAccountValues(LocalDate(2027, 3, 31), cash = 30_000L, holdings = 80_000L),
                SwingAccountValues(LocalDate(2027, 6, 30), cash = 40_000L, holdings = 80_000L)
            )
        )
        repository.saveSettlement(SwingTestData.q3Settlement)
        repository.addWithdrawalMark(SwingWithdrawalMark(3L, SWING_ID, Q3))
        // 舊帳戶結算 Q4，不提領：留下欠帳
        settleDraft(Q4, withdrawn = 0L)
    }

    @Test
    fun `新帳戶第一季從自己的錢算起 沒有欠帳`() = runTest {
        select(newId)
        clock.date = LocalDate(2027, 4, 2)

        val draft = prepare(q1)

        assertEquals(newId, draft.accountId)
        assertTrue(draft.isFirst)
        assertFalse(draft.isBackfill)
        assertEquals(LocalDate(2027, 1, 4), draft.startBaseDate)
        assertEquals(0L, draft.input.startBase)
        assertEquals(100_000L, draft.input.newCapital)
        assertEquals(0L, draft.input.carriedDebt)
        // H 110,000 − D 100,000 = 10,000，分紅一半
        assertEquals(10_000L, draft.result.excessProfit)
        assertEquals(5_000L, draft.input.withdrawn)
    }

    @Test
    fun `開戶的錢記在初始餘額時當成起點 只算一次`() = runTest {
        select(newId)
        clock.date = LocalDate(2027, 4, 2)
        source.openings.value += newId to SwingAccountOpening(LocalDate(2027, 1, 4), 100_000L)
        source.cashFlows.value += newId to emptyList()

        val draft = prepare(q1)

        assertEquals(100_000L, draft.input.startBase)
        assertEquals(0L, draft.input.newCapital)
        assertEquals(10_000L, draft.result.excessProfit)
    }

    @Test
    fun `新帳戶第二季接自己的第一季`() = runTest {
        select(newId)
        clock.date = LocalDate(2027, 4, 2)
        settleDraft(q1)
        clock.date = LocalDate(2027, 7, 1)

        val draft = prepare(q2)

        // L = 110,000 − 5,000
        assertEquals(105_000L, draft.input.startBase)
        assertEquals(0L, draft.input.carriedDebt)
        // 4/2 的分紅提領已標記，不算進 C
        assertEquals(0L, draft.input.newCapital)
    }

    @Test
    fun `新帳戶結算後 舊帳戶的紀錄和計算結果完全不變`() = runTest {
        val before = repository.settlements.value.ofAccount(SWING_ID)
        val resultsBefore = before.map { SwingSettlementCalculator.calculate(it.input) }
        val marksBefore = repository.marks.value
        select(newId)
        clock.date = LocalDate(2027, 4, 2)
        settleDraft(q1)

        assertEquals(before, repository.settlements.value.ofAccount(SWING_ID))
        assertEquals(marksBefore, repository.marks.value.filter { it.accountId == SWING_ID })
        val shown = observe(flowOf(SWING_ID)).first()
        assertEquals(before, shown.history.map { it.settlement })
        assertEquals(resultsBefore, shown.history.map { it.result })
        assertFalse(shown.isViewingSelected)
        assertTrue(shown.dueQuarters.isEmpty())
        assertNull(shown.currentPreview)
        assertNull(shown.debtStatus)
        assertTrue(shown.history.all { it.withdrawalWarning == null })
    }

    @Test
    fun `換回舊帳戶 接著舊帳戶的 Q4 轉出去的錢只算在舊帳戶`() = runTest {
        val q4Result = SwingSettlementCalculator.calculate(repository.settlements.value.ofAccount(SWING_ID).last().input)
        select(newId)
        clock.date = LocalDate(2027, 4, 2)
        settleDraft(q1)
        select(SWING_ID)

        val draft = prepare(q1)

        assertEquals(q4Result.retained, draft.input.startBase)
        assertEquals(q4Result.remainingDebt, draft.input.carriedDebt)
        assertEquals(-100_000L, draft.input.newCapital)
    }

    @Test
    fun `剛換新帳戶時 看得到這一季的試算 開戶前的季不能結算`() = runTest {
        select(newId)
        source.currentValues.value = mapOf(newId to SwingAccountValues(LocalDate(2027, 1, 5), 100_000L, 0L))
        clock.date = LocalDate(2027, 1, 5)

        val overview = observe().first()

        assertEquals(listOf(newId, SWING_ID), overview.tabs.map { it.id })
        assertTrue(overview.history.isEmpty())
        assertFalse(overview.needsFirstSettlement)
        assertTrue(overview.dueQuarters.isEmpty())
        assertEquals(q1, overview.startQuarter)
        val preview = overview.currentPreview!!
        assertEquals(0L, preview.input.startBase)
        assertEquals(100_000L, preview.input.newCapital)
        assertEquals(0L, preview.input.carriedDebt)
        assertEquals(0L, preview.result.excessProfit)
        assertThrows(SwingInputException::class.java) { runBlocking { prepare(Q4) } }
    }

    @Test
    fun `四月初只問新帳戶的第一季 舊帳戶不問`() = runTest {
        select(newId)
        clock.date = LocalDate(2027, 4, 1)

        assertEquals(listOf(q1), observeDue(newId).first().quarters)
        assertTrue(observeDue(SWING_ID).first().quarters.isEmpty())
        assertEquals(listOf(q1), observe().first().dueQuarters)
    }

    @Test
    fun `兩個帳戶同一季都有提領 刪除只刪自己的`() = runTest {
        clock.date = LocalDate(2027, 4, 2)
        settleDraft(q1, withdrawn = 1_000L)
        select(newId)
        settleDraft(q1)
        val oldMark = repository.marks.value.single { it.accountId == SWING_ID && it.quarter == q1 }

        deleteLast(newId, q1)

        assertTrue(repository.settlements.value.ofAccount(newId).isEmpty())
        assertEquals(listOf(Q3, Q4, q1), repository.settlements.value.ofAccount(SWING_ID).map { it.quarter })
        assertTrue(oldMark in repository.marks.value)
        assertTrue(source.cashFlows.value.getValue(SWING_ID).any { it.transactionId == oldMark.transactionId })
        assertTrue(source.cashFlows.value.getValue(newId).none { it.type == SwingCashFlowType.WITHDRAW })
    }

    @Test
    fun `舊帳戶的償還只扣舊帳戶的欠帳 不影響新帳戶`() = runTest {
        repay.recordNew(LocalDate(2027, 1, 2), 3_000L)
        val id = repository.repayments.value.single().id
        assertEquals(SWING_ID, repository.repayments.value.single().accountId)
        select(newId)
        clock.date = LocalDate(2027, 4, 2)
        settleDraft(q1)

        assertEquals(0L, repository.settlements.value.ofAccount(newId).single().input.carriedDebt)
        assertTrue(observe().first().debtStatus!!.settledRepayments.isEmpty())
        // 新帳戶結算過 Q1 了，但舊帳戶還沒：這筆償還還沒算進任何結算，可以刪
        deleteRepayment(id)
        assertTrue(repository.repayments.value.isEmpty())
    }

    @Test
    fun `打開結算頁以後換了帳戶就不存 免得存到別的帳戶`() = runTest {
        clock.date = LocalDate(2027, 4, 2)
        val draft = prepare(q1)
        select(newId)

        assertThrows(SwingInputException::class.java) {
            runBlocking { settle(SwingSettlementCommand(draft.accountId, q1, draft.input, null, null, false)) }
        }
        assertEquals(listOf(Q3, Q4), repository.settlements.value.map { it.quarter })
    }

    @Test
    fun `修改只動指定帳戶的最後一季`() = runTest {
        select(newId)
        clock.date = LocalDate(2027, 4, 2)
        settleDraft(q1)
        val old = repository.settlements.value.ofAccount(SWING_ID)
        val input = repository.settlements.value.ofAccount(newId).single().input

        updateLast(SwingSettlementCommand(newId, q1, input.copy(withdrawn = 1_000L), null, null, false))

        assertEquals(1_000L, repository.settlements.value.ofAccount(newId).single().input.withdrawn)
        assertEquals(old, repository.settlements.value.ofAccount(SWING_ID))
        assertThrows(SwingInputException::class.java) {
            runBlocking { updateLast(SwingSettlementCommand(SWING_ID, q1, input, null, null, false)) }
        }
    }

    @Test
    fun `換到很久以前就有的帳戶 第一季的起點用上季末的資產`() = runTest {
        val longId = 5L
        source.accounts.value += SwingAccount(longId, "長期", "TWD", cashManagementEnabled = true)
        source.openings.value += longId to SwingAccountOpening(LocalDate(2025, 5, 2), 0L)
        source.snapshots += longId to listOf(
            SwingAccountValues(LocalDate(2026, 12, 31), 10_000L, 490_000L),
            SwingAccountValues(LocalDate(2027, 3, 31), 10_000L, 500_000L)
        )
        select(longId)
        clock.date = LocalDate(2027, 4, 2)

        val overview = observe().first()
        assertTrue(overview.needsFirstSettlement)
        assertTrue(overview.dueQuarters.isEmpty())

        val draft = prepare(q1)
        assertEquals(500_000L, draft.input.startBase)
        assertEquals(LocalDate(2026, 12, 31), draft.startBaseDate)
        assertTrue(draft.isBackfill)
        assertEquals(10_000L, draft.result.excessProfit)
    }

    @Test
    fun `舊帳戶刪掉以後 紀錄還看得到`() = runTest {
        select(newId)
        source.accounts.value = source.accounts.value.filter { it.id != SWING_ID }

        val overview = observe(flowOf(SWING_ID)).first()

        assertEquals("已刪除的帳戶", overview.tabs.single { it.id == SWING_ID }.name)
        assertEquals(listOf(Q3, Q4), overview.history.map { it.settlement.quarter })
        assertTrue(overview.history.all { it.withdrawalWarning == null })
    }
}
