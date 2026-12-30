package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.fake.FakeSwingAccountSource
import com.example.stock.core.domain.swing.fake.FakeSwingClock
import com.example.stock.core.domain.swing.fake.FakeSwingRepository
import com.example.stock.core.domain.swing.fake.SwingTestData
import com.example.stock.core.domain.swing.fake.SwingTestData.Q3
import com.example.stock.core.domain.swing.fake.SwingTestData.Q4
import com.example.stock.core.domain.swing.fake.SwingTestData.SWING_ID
import com.example.stock.core.domain.swing.model.SwingAccountValues
import com.example.stock.core.domain.swing.model.SwingCashFlow
import com.example.stock.core.domain.swing.model.SwingCashFlowType
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingSettings
import com.example.stock.core.domain.swing.model.SwingSettlementCommand
import com.example.stock.core.domain.swing.model.SwingWithdrawalMark
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * 季結算以外償還欠帳（雜項 28）。情境：Q3 結算 M = 724、剩餘欠帳 N = 7,852，
 * 12 月把 7,852 領出來；記下之後 Q4 的 E 要是 0，C 也不能再扣一次。
 */
class SwingDebtRepaymentUseCaseTest {

    private val repository = FakeSwingRepository()
    private val source = FakeSwingAccountSource()
    private val clock = FakeSwingClock(LocalDate(2026, 12, 13))

    private val record = RecordSwingDebtRepaymentUseCase(repository, source, clock)
    private val delete = DeleteSwingDebtRepaymentUseCase(repository, source)
    private val prepare = PrepareSwingSettlementUseCase(repository, source, clock)
    private val settle = SettleSwingQuarterUseCase(repository, source, clock)
    private val observe = ObserveSwingOverviewUseCase(repository, source, clock, AssignLegacySwingRecordsUseCase(repository, source))

    private fun flow(id: Long, date: LocalDate, type: SwingCashFlowType, amount: Long) = SwingCashFlow(id, date, type, amount)

    private suspend fun coreFlows() = source.observeCashFlows(SWING_ID).first()

    @Before
    fun setUp() {
        repository.settings.value = SwingSettings(swingAccountId = SWING_ID)
        source.accounts.value = listOf(SwingTestData.swingAccount)
        source.cashFlows.value = mapOf(
            SWING_ID to listOf(
                flow(1, LocalDate(2026, 10, 1), SwingCashFlowType.DEPOSIT, 50_000L),
                flow(3, LocalDate(2026, 10, 3), SwingCashFlowType.WITHDRAW, 724L),
                flow(4, LocalDate(2026, 12, 10), SwingCashFlowType.WITHDRAW, 7_852L)
            )
        )
        source.currentValues.value = mapOf(SWING_ID to SwingAccountValues(LocalDate(2026, 12, 13), 100_000L, 200_000L))
        source.snapshots = mapOf(SWING_ID to listOf(SwingAccountValues(LocalDate(2026, 12, 31), 100_000L, 200_000L)))
    }

    private suspend fun withQ3() {
        repository.saveSettlement(SwingTestData.q3Settlement)
        repository.addWithdrawalMark(SwingWithdrawalMark(3L, SWING_ID, Q3))
    }

    @Test
    fun `新記一筆償還 核心多一筆出金 Q4 的 E 變 0 且 C 不重複扣`() = runTest {
        withQ3()
        record.recordNew(LocalDate(2026, 12, 13), 7_852L)

        val added = coreFlows().last()
        assertEquals(7_852L, added.amount)
        assertEquals(SwingCashFlowType.WITHDRAW, added.type)
        assertEquals(RecordSwingDebtRepaymentUseCase.NOTE, source.notes.last())
        val repayment = repository.repayments.value.single()
        assertEquals(added.transactionId, repayment.transactionId)
        assertTrue(repayment.createdCoreWithdrawal)

        clock.date = LocalDate(2027, 1, 5)
        val draft = prepare(Q4)
        assertEquals(0L, draft.input.carriedDebt)
        assertEquals(7_852L, draft.debtRepaid)
        // C = 入金 50,000 − 12/10 那筆 7,852（沒記成償還）；新記的償還不算
        assertEquals(42_148L, draft.input.newCapital)
    }

    @Test
    fun `連到核心已有的出金 不再新增出金 那筆也不算進 C`() = runTest {
        withQ3()
        record.linkExisting(4L)

        assertEquals(3, coreFlows().size)
        val repayment = repository.repayments.value.single()
        assertEquals(LocalDate(2026, 12, 10), repayment.date)
        assertEquals(7_852L, repayment.amount)
        assertFalse(repayment.createdCoreWithdrawal)

        clock.date = LocalDate(2027, 1, 5)
        val draft = prepare(Q4)
        assertEquals(0L, draft.input.carriedDebt)
        assertEquals(50_000L, draft.input.newCapital)
    }

    @Test
    fun `不設上限 多還的部分讓 E 變負數 仍然可以結算`() = runTest {
        withQ3()
        record.recordNew(LocalDate(2026, 12, 13), 10_000L)

        clock.date = LocalDate(2027, 1, 5)
        val draft = prepare(Q4)
        assertEquals(-2_148L, draft.input.carriedDebt)

        settle(SwingSettlementCommand(SWING_ID, Q4, draft.input, null, null, recordWithdrawal = false))
        assertEquals(Q4, repository.settlements.value.last().quarter)
    }

    @Test
    fun `即時試算與總覽的目前欠帳都扣掉本季償還`() = runTest {
        withQ3()
        record.recordNew(LocalDate(2026, 12, 13), 2_000L)

        val overview = observe().first()
        assertEquals(5_852L, overview.currentPreview?.input?.carriedDebt)
        val status = overview.debtStatus!!
        assertEquals(7_852L, status.remainingDebt)
        assertEquals(5_852L, status.outstandingDebt)
        // 12/10 那筆還沒算成任何東西，可以改記成償還；新記的那筆已經連上，不能再選
        assertEquals(listOf(4L), status.linkableWithdrawals.map { it.transactionId })
    }

    @Test
    fun `沒有結算紀錄 日期在已結算季內或晚於今天都不能記`() = runTest {
        assertThrows(SwingInputException::class.java) { kotlinx.coroutines.runBlocking { record.recordNew(LocalDate(2026, 12, 13), 1L) } }
        withQ3()
        assertThrows(SwingInputException::class.java) { kotlinx.coroutines.runBlocking { record.recordNew(LocalDate(2026, 9, 30), 1L) } }
        assertThrows(SwingInputException::class.java) { kotlinx.coroutines.runBlocking { record.recordNew(LocalDate(2026, 12, 14), 1L) } }
        assertThrows(SwingInputException::class.java) { kotlinx.coroutines.runBlocking { record.recordNew(LocalDate(2026, 12, 13), 0L) } }
        assertTrue(repository.repayments.value.isEmpty())
    }

    @Test
    fun `分紅提領或已經連過的出金不能再記成償還`() = runTest {
        withQ3()
        record.linkExisting(4L)

        assertThrows(SwingInputException::class.java) { kotlinx.coroutines.runBlocking { record.linkExisting(4L) } }
        // 3 號是 Q3 的分紅提領，而且日期在 Q3
        assertThrows(SwingInputException::class.java) { kotlinx.coroutines.runBlocking { record.linkExisting(3L) } }
    }

    @Test
    fun `償還記不進來時把剛新增的出金刪掉`() = runTest {
        withQ3()
        repository.failAddRepayment = true

        assertThrows(IllegalStateException::class.java) {
            kotlinx.coroutines.runBlocking { record.recordNew(LocalDate(2026, 12, 13), 7_852L) }
        }
        assertEquals(3, coreFlows().size)
    }

    @Test
    fun `刪除償還 App 記的出金一起刪 連結的出金留著 已結算的不能刪`() = runTest {
        withQ3()
        record.recordNew(LocalDate(2026, 12, 13), 7_852L)
        record.linkExisting(4L)
        val (created, linked) = repository.repayments.value.partition { it.createdCoreWithdrawal }

        delete(created.single().id)
        delete(linked.single().id)
        assertTrue(repository.repayments.value.isEmpty())
        assertEquals(listOf(1L, 3L, 4L), coreFlows().map { it.transactionId })

        record.linkExisting(4L)
        clock.date = LocalDate(2027, 1, 5)
        settle(SwingSettlementCommand(SWING_ID, Q4, prepare(Q4).input, null, null, recordWithdrawal = false))
        val id = repository.repayments.value.single().id
        assertThrows(SwingInputException::class.java) { kotlinx.coroutines.runBlocking { delete(id) } }
    }
}
