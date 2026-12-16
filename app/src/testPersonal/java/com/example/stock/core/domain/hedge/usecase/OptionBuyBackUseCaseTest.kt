package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.OptionBuyBackCalculator
import com.example.stock.core.domain.hedge.fake.FakeCoreCashTransferWriter
import com.example.stock.core.domain.hedge.fake.FakeCoreSpotBuyWriter
import com.example.stock.core.domain.hedge.fake.FakeFuturesCashTransferRepository
import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.fake.FakeOptionIncomeTransferRepository
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.OptionBuyBackInput
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 卡 57（2026-12-14）：收租買回只記一次，和核心現貨買進成對寫入、成對刪除 */
class OptionBuyBackUseCaseTest {

    private val writer = FakeCoreSpotBuyWriter(estimatedFee = 25L)
    private val transfers = FakeOptionIncomeTransferRepository()
    private val record = RecordOptionBuyBackUseCase(writer, transfers)
    private val env = HedgeTestEnvironment()
    private val cashWriter = FakeCoreCashTransferWriter(env.spot)
    private val futuresTransfers = FakeFuturesCashTransferRepository()
    private val deleteFutures = DeleteFuturesCashTransferUseCase(cashWriter, futuresTransfers, transfers)
    private val recordFutures = RecordFuturesCashTransferUseCase(
        FuturesCashTransferValidator(env.spot, env.cashAccountConfigs),
        cashWriter,
        futuresTransfers,
        PreviewShortProfitRewardUseCase(env.rules)
    )
    private val delete = DeleteOptionIncomeTransferUseCase(writer, transfers, deleteFutures)
    private val add = AddOptionIncomeTransferUseCase(transfers, recordFutures, deleteFutures)

    private val day = LocalDate(2026, 12, 15)

    private fun input(
        priceTimes100: Long = 19_525L,
        shares: Long = 100L,
        fee: Long? = null,
        note: String = ""
    ) = OptionBuyBackInput(day, 1L, "0050", "元大台灣50", priceTimes100, shares, fee, note)

    private suspend fun errorOf(block: suspend () -> Unit): String? =
        try {
            block()
            null
        } catch (e: HedgeInputException) {
            e.reason
        }

    @Test
    fun `買回金額和核心一樣，成交金額捨去到元再加手續費`() {
        assertEquals(19_525L, OptionBuyBackCalculator.subtotal(19_525L, 100L))
        assertEquals(19_545L, OptionBuyBackCalculator.total(19_525L, 100L, 20L))
        // 33.33 × 7 = 233.31 → 233
        assertEquals(233L, OptionBuyBackCalculator.subtotal(3_333L, 7L))
    }

    @Test
    fun `記一次買回會同時寫核心現貨買進和收租紀錄`() = runTest {
        val id = record(input(note = "回到進場點"))

        val core = writer.entries.value.values.single()
        assertEquals(1L, core.accountId)
        assertEquals("0050", core.symbol)
        assertEquals(19_525L, core.priceTimes100)
        assertEquals(100L, core.shares)
        assertEquals(25L, core.fee)
        assertEquals(19_550L, core.total)
        assertTrue(core.note.startsWith(RecordOptionBuyBackUseCase.CORE_NOTE))

        val transfer = transfers.getById(id)
        assertNotNull(transfer)
        assertEquals(OptionIncomeTransferKind.BUY_BACK, transfer!!.kind)
        assertEquals(19_550L, transfer.amount)
        assertEquals(writer.entries.value.keys.single(), transfer.coreTransactionId)
        assertEquals("回到進場點", transfer.note)
    }

    @Test
    fun `有填手續費就用填的`() = runTest {
        record(input(fee = 0L))
        assertEquals(19_525L, writer.entries.value.values.single().total)
    }

    @Test
    fun `收租紀錄寫入失敗時取消核心那筆`() = runTest {
        transfers.failOnAdd = true
        val error = errorOf { record(input()) }
        assertNotNull(error)
        assertTrue(writer.entries.value.isEmpty())
        assertTrue(transfers.items.value.isEmpty())
    }

    @Test
    fun `核心寫入失敗時不留收租紀錄`() = runTest {
        writer.failOnInsert = true
        assertNotNull(errorOf { record(input()) })
        assertTrue(transfers.items.value.isEmpty())
    }

    @Test
    fun `成交價或股數不合法時不寫任何一邊`() = runTest {
        assertEquals("成交價要大於 0", errorOf { record(input(priceTimes100 = 0L)) })
        assertEquals("股數要大於 0", errorOf { record(input(shares = 0L)) })
        assertEquals("手續費不能是負數", errorOf { record(input(fee = -1L)) })
        assertTrue(writer.entries.value.isEmpty())
        assertTrue(transfers.items.value.isEmpty())
    }

    @Test
    fun `刪除買回會連同核心那筆一起刪`() = runTest {
        val id = record(input())
        delete(id)
        assertTrue(writer.entries.value.isEmpty())
        assertTrue(transfers.items.value.isEmpty())
    }

    @Test
    fun `核心那筆已被刪掉時刪除買回不報錯`() = runTest {
        val id = record(input())
        writer.entries.value = emptyMap()
        delete(id)
        assertTrue(transfers.items.value.isEmpty())
    }

    @Test
    fun `可花紀錄刪除時不動核心`() = runTest {
        record(input())
        val spendId = add(OptionIncomeTransfer(date = day, kind = OptionIncomeTransferKind.SPEND, amount = 500L))
        delete(spendId)
        assertEquals(1, writer.entries.value.size)
        assertEquals(1, transfers.items.value.size)
    }

    @Test
    fun `一般紀錄不能直接記買回`() = runTest {
        val error = errorOf {
            add(OptionIncomeTransfer(date = day, kind = OptionIncomeTransferKind.BUY_BACK, amount = 500L))
        }
        assertNotNull(error)
        assertTrue(transfers.items.value.isEmpty())
    }
}
