package com.example.stock.core.domain.swing.usecase

import com.example.stock.core.domain.swing.fake.FakeSwingAccountSource
import com.example.stock.core.domain.swing.fake.FakeSwingClock
import com.example.stock.core.domain.swing.fake.FakeSwingRepository
import com.example.stock.core.domain.swing.fake.SwingTestData
import com.example.stock.core.domain.swing.fake.SwingTestData.Q3
import com.example.stock.core.domain.swing.fake.SwingTestData.Q4
import com.example.stock.core.domain.swing.fake.SwingTestData.SWING_ID
import com.example.stock.core.domain.swing.model.SwingAccountValues
import com.example.stock.core.domain.swing.model.SwingAllocationBucket
import com.example.stock.core.domain.swing.model.SwingCashFlow
import com.example.stock.core.domain.swing.model.SwingCashFlowType
import com.example.stock.core.domain.swing.model.SwingInputException
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingSettings
import com.example.stock.core.domain.swing.model.SwingSettlementCommand
import com.example.stock.core.domain.swing.model.SwingWithdrawalMark
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 結算、修改、刪除與預設值（卡 41） */
class SwingSettlementUseCaseTest {

    private val repository = FakeSwingRepository()
    private val source = FakeSwingAccountSource()
    private val clock = FakeSwingClock(LocalDate(2027, 1, 5))

    private val prepare = PrepareSwingSettlementUseCase(repository, source, clock)
    private val settle = SettleSwingQuarterUseCase(repository, source, clock)
    private val updateLast = UpdateLastSwingSettlementUseCase(repository)
    private val deleteLast = DeleteLastSwingSettlementUseCase(repository, source)

    private fun flow(id: Long, date: LocalDate, type: SwingCashFlowType, amount: Long) = SwingCashFlow(id, date, type, amount)

    @Before
    fun setUp() {
        repository.settings.value = SwingSettings(swingAccountId = SWING_ID)
        source.accounts.value = listOf(SwingTestData.swingAccount)
        source.cashFlows.value = mapOf(
            SWING_ID to listOf(
                flow(1, LocalDate(2026, 10, 1), SwingCashFlowType.DEPOSIT, 50_000L),
                flow(2, LocalDate(2026, 11, 15), SwingCashFlowType.WITHDRAW, 227_090L),
                // Q3 的分紅提領（已標記）
                flow(3, LocalDate(2026, 10, 3), SwingCashFlowType.WITHDRAW, 724L)
            )
        )
        source.snapshots = mapOf(
            SWING_ID to listOf(
                SwingAccountValues(LocalDate(2026, 12, 30), cash = 1L, holdings = 1L),
                SwingAccountValues(LocalDate(2026, 12, 31), cash = 100_000L, holdings = 200_000L),
                SwingAccountValues(LocalDate(2027, 1, 2), cash = 9L, holdings = 9L)
            )
        )
        source.benchmarkCloses = mapOf(LocalDate(2026, 9, 30) to 11_240L, LocalDate(2026, 12, 31) to 11_500L)
    }

    private suspend fun withQ3() {
        repository.saveSettlement(SwingTestData.q3Settlement)
        repository.addWithdrawalMark(SwingWithdrawalMark(3L, SWING_ID, Q3))
    }

    // ---------- 預設值 ----------

    @Test
    fun `Q4 的預設值接上 Q3 並排除分紅提領`() = runTest {
        withQ3()

        val draft = prepare(Q4)

        assertFalse(draft.isFirst)
        assertEquals(437_121L, draft.input.startBase)
        assertEquals(7_852L, draft.input.carriedDebt)
        assertEquals(-177_090L, draft.input.newCapital)
        assertEquals(100_000L, draft.input.endCash)
        assertEquals(200_000L, draft.input.endHoldings)
        assertEquals(LocalDate(2026, 12, 31), draft.endValuesDate)
        // D = 260,031、I = 39,969、J = 19,984.5 → 19,985 + 7,852
        assertEquals(27_837L, draft.result.entitledDividend)
        // M 預設等於 K
        assertEquals(27_837L, draft.input.withdrawn)
        assertEquals(draft.result.withdrawable, draft.input.withdrawn)
        assertEquals(11_240L, draft.benchmarkStartPriceTimes100)
        assertEquals(11_500L, draft.benchmarkEndPriceTimes100)
    }

    @Test
    fun `還沒有紀錄時補登第一季 起點與欠帳是 0 快照找不到時 F G 是 0`() = runTest {
        source.snapshots = emptyMap()

        val draft = prepare(Q3)

        assertTrue(draft.isFirst)
        assertEquals(0L, draft.input.startBase)
        assertEquals(0L, draft.input.carriedDebt)
        assertEquals(0L, draft.input.endCash)
        assertNull(draft.endValuesDate)
    }

    @Test
    fun `還沒結束的季與跳過的季不能準備結算`() = runTest {
        withQ3()

        assertThrows(SwingInputException::class.java) { kotlinx.coroutines.runBlocking { prepare(SwingQuarter(2027, 1)) } }
        clock.date = LocalDate(2027, 4, 1)
        assertThrows(SwingInputException::class.java) { kotlinx.coroutines.runBlocking { prepare(SwingQuarter(2027, 1)) } }
    }

    @Test
    fun `沒選波段帳戶時不能準備結算`() = runTest {
        repository.settings.value = SwingSettings()

        assertThrows(SwingInputException::class.java) { kotlinx.coroutines.runBlocking { prepare(Q3) } }
    }

    // ---------- 結算 ----------

    @Test
    fun `補登 Q3 不記錄提領 存下凍結值與分配明細`() = runTest {
        settle(SwingSettlementCommand(SWING_ID, Q3, SwingTestData.q3Input, 10_935L, 11_240L, recordWithdrawal = false))

        val saved = repository.settlements.value.single()
        assertEquals(SwingTestData.q3Input, saved.input)
        assertEquals(LocalDate(2027, 1, 5), saved.settledDate)
        assertEquals(listOf(217L, 217L, 72L, 72L, 144L), saved.allocations.map { it.amount })
        assertTrue(repository.marks.value.isEmpty())
        assertTrue(source.notes.isEmpty())
    }

    @Test
    fun `結算 Q4 並記錄提領 在核心新增出金並標記`() = runTest {
        withQ3()
        val draft = prepare(Q4)

        settle(SwingSettlementCommand(SWING_ID, Q4, draft.input, null, null, recordWithdrawal = true))

        assertEquals(listOf(Q3, Q4), repository.settlements.value.map { it.quarter })
        val mark = repository.marks.value.single { it.quarter == Q4 }
        val withdrawal = source.cashFlows.value.getValue(SWING_ID).single { it.transactionId == mark.transactionId }
        assertEquals(27_837L, withdrawal.amount)
        assertEquals(LocalDate(2027, 1, 5), withdrawal.date)
        assertEquals(listOf("2026 Q4 分紅提領"), source.notes)
    }

    @Test
    fun `提領 0 元時不新增出金`() = runTest {
        withQ3()
        val draft = prepare(Q4)

        settle(SwingSettlementCommand(SWING_ID, Q4, draft.input.copy(withdrawn = 0L), null, null, recordWithdrawal = true))

        assertEquals(2, repository.settlements.value.size)
        assertTrue(source.notes.isEmpty())
    }

    @Test
    fun `記錄出金失敗時結算一併取消`() = runTest {
        withQ3()
        val draft = prepare(Q4)
        source.failAddWithdrawal = true

        assertThrows(IllegalStateException::class.java) {
            kotlinx.coroutines.runBlocking { settle(SwingSettlementCommand(SWING_ID, Q4, draft.input, null, null, recordWithdrawal = true)) }
        }
        assertEquals(listOf(Q3), repository.settlements.value.map { it.quarter })
    }

    @Test
    fun `提領超過可提領或不是下一季時拒絕`() = runTest {
        withQ3()
        val draft = prepare(Q4)

        assertThrows(SwingInputException::class.java) {
            kotlinx.coroutines.runBlocking {
                settle(SwingSettlementCommand(SWING_ID, Q4, draft.input.copy(withdrawn = draft.input.withdrawn + 1), null, null, false))
            }
        }
        assertThrows(SwingInputException::class.java) {
            kotlinx.coroutines.runBlocking { settle(SwingSettlementCommand(SWING_ID, Q3, SwingTestData.q3Input, null, null, false)) }
        }
        assertEquals(listOf(Q3), repository.settlements.value.map { it.quarter })
    }

    // ---------- 修改與刪除 ----------

    @Test
    fun `修改最後一季保留原本的結算日期`() = runTest {
        withQ3()

        updateLast(SwingSettlementCommand(SWING_ID, Q3, SwingTestData.q3Input.copy(withdrawn = 500L), 10_935L, 11_240L, false))

        val saved = repository.settlements.value.single()
        assertEquals(500L, saved.input.withdrawn)
        assertEquals(SwingTestData.q3Settlement.settledDate, saved.settledDate)
        assertEquals(150L, saved.allocations.first().amount)
    }

    @Test
    fun `改過分配項目後 修改舊的一季還是照結算當時的項目和比例`() = runTest {
        withQ3()
        val original = SwingTestData.q3Settlement.allocations
        repository.buckets.value = listOf(SwingAllocationBucket(name = "全部現金", ratioBp = 10_000L, sortOrder = 0))

        updateLast(SwingSettlementCommand(SWING_ID, Q3, SwingTestData.q3Input, 10_935L, 11_240L, false))

        assertEquals(original, repository.settlements.value.single().allocations)
    }

    @Test
    fun `只能修改與刪除最後一季`() = runTest {
        withQ3()
        settle(SwingSettlementCommand(SWING_ID, Q4, prepare(Q4).input, null, null, recordWithdrawal = false))

        assertThrows(SwingInputException::class.java) {
            kotlinx.coroutines.runBlocking { updateLast(SwingSettlementCommand(SWING_ID, Q3, SwingTestData.q3Input, null, null, false)) }
        }
        assertThrows(SwingInputException::class.java) { kotlinx.coroutines.runBlocking { deleteLast(SWING_ID, Q3) } }
    }

    @Test
    fun `刪除最後一季時一併刪掉核心的分紅提領出金與標記`() = runTest {
        withQ3()
        settle(SwingSettlementCommand(SWING_ID, Q4, prepare(Q4).input, null, null, recordWithdrawal = true))
        val transactionId = repository.marks.value.single { it.quarter == Q4 }.transactionId

        deleteLast(SWING_ID, Q4)

        assertEquals(listOf(Q3), repository.settlements.value.map { it.quarter })
        assertTrue(repository.marks.value.none { it.quarter == Q4 })
        assertTrue(source.cashFlows.value.getValue(SWING_ID).none { it.transactionId == transactionId })
        // Q3 的標記不受影響
        assertEquals(listOf(3L), repository.marks.value.map { it.transactionId })
    }
}
