package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.FakeCoreCashTransferWriter
import com.example.stock.core.domain.hedge.fake.FakeCoreSpotBuyWriter
import com.example.stock.core.domain.hedge.fake.FakeFuturesCashTransferRepository
import com.example.stock.core.domain.hedge.fake.FakeOptionIncomeTransferRepository
import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.HedgeCashAccountConfig
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.model.SpotAccount
import java.math.BigDecimal
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * 卡 57 收租買回。2026-12-17（Ricky）：不再寫核心現貨買進，改記一筆一般期貨出金、全額進選的現金帳戶，
 * 兩筆成對寫入、成對刪除；股票他自己到交易紀錄記。舊的買回紀錄（連著核心那筆買進）刪除時照舊一起刪。
 */
class OptionBuyBackUseCaseTest {

    private val env = HedgeTestEnvironment()
    private val cashWriter = FakeCoreCashTransferWriter(env.spot)
    private val futures = FakeFuturesCashTransferRepository()
    private val transfers = FakeOptionIncomeTransferRepository()
    private val spotBuyWriter = FakeCoreSpotBuyWriter()
    private val validator = FuturesCashTransferValidator(env.spot, env.cashAccountConfigs)
    private val preview = PreviewShortProfitRewardUseCase(env.rules)
    private val recordFutures = RecordFuturesCashTransferUseCase(validator, cashWriter, futures, preview)
    private val updateFutures = UpdateFuturesCashTransferUseCase(validator, cashWriter, futures, preview, transfers)
    private val deleteFutures = DeleteFuturesCashTransferUseCase(cashWriter, futures, transfers)
    private val record = RecordOptionBuyBackUseCase(recordFutures, deleteFutures, transfers)
    private val delete = DeleteOptionIncomeTransferUseCase(spotBuyWriter, transfers, deleteFutures)
    private val add = AddOptionIncomeTransferUseCase(transfers, recordFutures, deleteFutures)

    private val day = LocalDate(2026, 12, 17)

    @Before
    fun setUp() {
        env.spot.accounts.value = listOf(
            SpotAccount(1L, "A", "TWD", cashManagementEnabled = true),
            SpotAccount(2L, "長期投資", "TWD", cashManagementEnabled = true)
        )
        env.spot.cashBalances.value = mapOf(1L to BigDecimal(50_000), 2L to BigDecimal(10_000))
        env.cashAccountConfigs.configs.value = listOf(HedgeCashAccountConfig(1L, true), HedgeCashAccountConfig(2L, true))
    }

    private suspend fun errorOf(block: suspend () -> Unit): String? =
        try {
            block()
            null
        } catch (e: HedgeInputException) {
            e.reason
        }

    @Test
    fun `記一次買回 多一筆一般期貨出金 全額進選的現金帳戶 兩筆互相記住`() = runTest {
        val id = record(day, 20_000L, 2L, "回到進場點")

        val withdrawal = futures.transfers.value.single()
        assertEquals(FuturesCashTransferDirection.WITHDRAW, withdrawal.direction)
        assertEquals(day, withdrawal.date)
        assertEquals(20_000L, withdrawal.amount)
        assertEquals(2L, withdrawal.cashAccountId)
        assertEquals(0L, withdrawal.rewardAmount)
        assertEquals("收租買回：回到進場點", withdrawal.note)

        val cash = cashWriter.entries.value.values.single()
        assertEquals(2L, cash.accountId)
        assertEquals(20_000L, cash.amount)
        assertEquals(withdrawal.coreTransactionId, cashWriter.entries.value.keys.single())

        val transfer = transfers.getById(id)!!
        assertEquals(OptionIncomeTransferKind.BUY_BACK, transfer.kind)
        assertEquals(20_000L, transfer.amount)
        assertEquals("回到進場點", transfer.note)
        assertEquals(withdrawal.id, transfer.futuresTransferId)
        assertNull(transfer.coreTransactionId)
        assertTrue(spotBuyWriter.entries.value.isEmpty())
    }

    @Test
    fun `沒選現金帳戶或金額不對時 什麼都不記`() = runTest {
        assertEquals("請選買回的錢要進哪個現金帳戶", errorOf { record(day, 1_000L, null, "") })
        assertEquals("金額要大於 0", errorOf { record(day, 0L, 2L, "") })
        assertTrue(futures.transfers.value.isEmpty())
        assertTrue(cashWriter.entries.value.isEmpty())
        assertTrue(transfers.items.value.isEmpty())
    }

    @Test
    fun `買回那筆寫入失敗 剛記的出金和現金那筆都取消`() = runTest {
        transfers.failOnAdd = true
        assertNotNull(errorOf { record(day, 1_000L, 2L, "") })
        assertTrue(futures.transfers.value.isEmpty())
        assertTrue(cashWriter.entries.value.isEmpty())
        assertTrue(transfers.items.value.isEmpty())
    }

    @Test
    fun `刪買回 連動的出金和現金那筆一起刪`() = runTest {
        val id = record(day, 1_000L, 2L, "")
        delete(id)
        assertTrue(transfers.items.value.isEmpty())
        assertTrue(futures.transfers.value.isEmpty())
        assertTrue(cashWriter.entries.value.isEmpty())
    }

    @Test
    fun `在期貨出入金改那筆出金的日期和金額 買回跟著改`() = runTest {
        record(day, 1_000L, 2L, "")
        val withdrawal = futures.transfers.value.single()
        val newDay = LocalDate(2026, 12, 18)
        updateFutures(withdrawal.id, newDay, 1_500L, 2L, withdrawal.note, isShortProfit = false)

        val buyBack = transfers.items.value.single()
        assertEquals(newDay, buyBack.date)
        assertEquals(1_500L, buyBack.amount)
    }

    @Test
    fun `不勾同時記期貨出金 只記買回 不記出金也不進現金帳戶 也不用選帳戶`() = runTest {
        val id = record(day, 5_449L, null, "沒搬錢", withFuturesWithdrawal = false)

        val transfer = transfers.getById(id)!!
        assertEquals(OptionIncomeTransferKind.BUY_BACK, transfer.kind)
        assertEquals(5_449L, transfer.amount)
        assertEquals("沒搬錢", transfer.note)
        assertNull(transfer.futuresTransferId)
        assertNull(transfer.coreTransactionId)
        assertTrue(futures.transfers.value.isEmpty())
        assertTrue(cashWriter.entries.value.isEmpty())
        assertTrue(spotBuyWriter.entries.value.isEmpty())
    }

    @Test
    fun `不勾時金額不對 什麼都不記`() = runTest {
        assertEquals("金額要大於 0", errorOf { record(day, 0L, null, "", withFuturesWithdrawal = false) })
        assertTrue(transfers.items.value.isEmpty())
    }

    @Test
    fun `刪不連動的買回 不動期貨和現金帳戶`() = runTest {
        recordFutures(day, FuturesCashTransferDirection.WITHDRAW, 3_000L, 1L)
        val before = futures.transfers.value
        val cashBefore = cashWriter.entries.value

        val id = record(day, 1_000L, 2L, "", withFuturesWithdrawal = false)
        delete(id)

        assertTrue(transfers.items.value.isEmpty())
        assertEquals(before, futures.transfers.value)
        assertEquals(cashBefore, cashWriter.entries.value)
    }

    @Test
    fun `改別的期貨出金 不連動的買回不會跟著改`() = runTest {
        recordFutures(day, FuturesCashTransferDirection.WITHDRAW, 3_000L, 1L)
        record(day, 1_000L, null, "", withFuturesWithdrawal = false)
        val withdrawal = futures.transfers.value.single()
        updateFutures(withdrawal.id, LocalDate(2026, 12, 18), 4_000L, 1L, withdrawal.note, isShortProfit = false)

        val buyBack = transfers.items.value.single()
        assertEquals(day, buyBack.date)
        assertEquals(1_000L, buyBack.amount)
    }

    @Test
    fun `預設帳戶 跳過不連動的買回`() = runTest {
        val getDefault = GetDefaultBuyBackAccountUseCase(
            transfers,
            futures,
            GetDefaultTransferAccountUseCase(env.spot, env.cashAccountConfigs, futures)
        )
        record(day, 1_000L, 2L, "")
        record(LocalDate(2026, 12, 18), 1_000L, null, "", withFuturesWithdrawal = false)
        assertEquals(2L, getDefault())
    }

    @Test
    fun `舊的買回紀錄 刪除時連同核心那筆現貨買進一起刪`() = runTest {
        spotBuyWriter.entries.value = setOf(100L)
        val id = transfers.add(
            OptionIncomeTransfer(date = day, kind = OptionIncomeTransferKind.BUY_BACK, amount = 19_550L, coreTransactionId = 100L)
        )
        delete(id)
        assertTrue(spotBuyWriter.entries.value.isEmpty())
        assertTrue(transfers.items.value.isEmpty())
    }

    @Test
    fun `核心那筆已被刪掉時刪除舊買回不報錯`() = runTest {
        val id = transfers.add(
            OptionIncomeTransfer(date = day, kind = OptionIncomeTransferKind.BUY_BACK, amount = 19_550L, coreTransactionId = 100L)
        )
        delete(id)
        assertTrue(transfers.items.value.isEmpty())
    }

    @Test
    fun `一般紀錄不能直接記買回`() = runTest {
        assertNotNull(
            errorOf { add(OptionIncomeTransfer(date = day, kind = OptionIncomeTransferKind.BUY_BACK, amount = 500L)) }
        )
        assertTrue(transfers.items.value.isEmpty())
    }

    @Test
    fun `預設帳戶 用上一筆買回進的帳戶 沒有就照期貨出入金頁的規則`() = runTest {
        val getDefault = GetDefaultBuyBackAccountUseCase(
            transfers,
            futures,
            GetDefaultTransferAccountUseCase(env.spot, env.cashAccountConfigs, futures)
        )
        recordFutures(day, FuturesCashTransferDirection.WITHDRAW, 1_000L, 1L)
        assertEquals(1L, getDefault())

        record(day, 1_000L, 2L, "")
        recordFutures(LocalDate(2026, 12, 18), FuturesCashTransferDirection.WITHDRAW, 1_000L, 1L)
        assertEquals(2L, getDefault())
    }
}
