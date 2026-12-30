package com.example.stock.core.domain.stockmove

import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.stockmove.StockMoveTestLedger.Companion.NEW
import com.example.stock.core.domain.stockmove.StockMoveTestLedger.Companion.OLD
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** 換帳戶的流程：預覽不寫入、寫入後通知 hook（2026-12-30） */
class MoveTransactionsUseCaseTest {

    private val ledger = StockMoveTestLedger()
    private val records = mutableListOf<StockMoveRecord>()
    private var failing = false
    private val hook = object : StockMoveHook {
        override suspend fun noticesBefore(plan: StockMovePlan): List<StockMoveNotice> {
            if (failing) throw IllegalStateException("算不出來")
            return listOf(StockMoveNotice("說明"))
        }

        override suspend fun onMoved(record: StockMoveRecord) {
            if (failing) throw IllegalStateException("寫入失敗")
            records += record
        }
    }
    private val settings = mockk<SettingsRepository> { every { costBasisMethodFlow } returns flowOf(CostBasisMethod.AVERAGE_COST) }
    private val clock = object : Clock {
        override fun now(): Instant = Instant.parse("2026-12-30T04:00:00Z")
    }
    private val useCase = MoveTransactionsUseCase(ledger, settings, ledger.planner, setOf(hook), clock)

    @Before
    fun setUp() {
        ledger.add(OLD, TransactionType.DEPOSIT, LocalDate(2026, 1, 5), total = 100_000.0)
        ledger.buy(OLD, "1111", LocalDate(2026, 2, 3), price = 100.0, shares = 100)
        ledger.setPrice("1111", 130.0)
    }

    @Test
    fun `預覽只說明 不寫入`() = runTest {
        val before = ledger.of(OLD)

        val preview = useCase.preview(OLD, NEW) { it.symbol == "1111" }!!

        assertEquals(1, preview.plan.addedToSource)
        assertEquals(listOf(StockMoveNotice("說明")), preview.notices)
        assertEquals(before, ledger.of(OLD))
    }

    @Test
    fun `移動後通知 hook 帶著補的現金紀錄和市值`() = runTest {
        assertEquals(StockMoveResult.MOVED, useCase(OLD, NEW) { it.symbol == "1111" })

        assertEquals(90_000.0, ledger.cash(OLD), 0.0)
        assertEquals(0.0, ledger.cash(NEW), 0.0)
        val item = records.single().items.single()
        assertEquals(LocalDate(2026, 12, 30), records.single().date)
        assertEquals(13_000.0, item.valueOut, 0.0)
        assertEquals((ledger.of(OLD) + ledger.of(NEW)).filter { it.note.startsWith("換帳戶") }.map { it.id }, item.cashEntryIds)
    }

    @Test
    fun `hook 失敗時股票照樣移好 回傳要提醒`() = runTest {
        failing = true

        assertEquals(emptyList<StockMoveNotice>(), useCase.preview(OLD, NEW) { it.symbol == "1111" }!!.notices)
        assertEquals(StockMoveResult.MOVED_WITHOUT_RECORD, useCase(OLD, NEW) { it.symbol == "1111" })
        assertEquals(90_000.0, ledger.cash(OLD), 0.0)
    }

    @Test
    fun `同一個帳戶或沒選到東西時不做事`() = runTest {
        assertNull(useCase.preview(OLD, OLD) { true })
        assertEquals(StockMoveResult.NOTHING, useCase(OLD, NEW) { it.symbol == "沒有" })
        assertEquals(emptyList<StockMoveRecord>(), records)
    }
}
