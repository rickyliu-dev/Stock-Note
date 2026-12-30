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
 * 以前記的收租買回（2026-12-30 起不再新增，改看備用金池的可買回）：連著期貨出金或核心現貨買進的，
 * 刪除和修改照舊連動。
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

    /** 照改版前的樣子放一筆買回：[accountId] 有值時連著一筆進那個現金帳戶的期貨出金 */
    private suspend fun pastBuyBack(date: LocalDate, amount: Long, accountId: Long?): Long {
        val futuresId = accountId?.let { recordFutures(date, FuturesCashTransferDirection.WITHDRAW, amount, it, "收租買回") }
        return transfers.add(
            OptionIncomeTransfer(date = date, kind = OptionIncomeTransferKind.BUY_BACK, amount = amount, futuresTransferId = futuresId)
        )
    }

    @Test
    fun `刪買回 連動的出金和現金那筆一起刪`() = runTest {
        val id = pastBuyBack(day, 1_000L, 2L)
        delete(id)
        assertTrue(transfers.items.value.isEmpty())
        assertTrue(futures.transfers.value.isEmpty())
        assertTrue(cashWriter.entries.value.isEmpty())
    }

    @Test
    fun `在期貨出入金改那筆出金的日期和金額 買回跟著改`() = runTest {
        pastBuyBack(day, 1_000L, 2L)
        val withdrawal = futures.transfers.value.single()
        val newDay = LocalDate(2026, 12, 18)
        updateFutures(withdrawal.id, newDay, 1_500L, 2L, withdrawal.note, isShortProfit = false)

        val buyBack = transfers.items.value.single()
        assertEquals(newDay, buyBack.date)
        assertEquals(1_500L, buyBack.amount)
    }

    @Test
    fun `刪不連動的買回 不動期貨和現金帳戶`() = runTest {
        recordFutures(day, FuturesCashTransferDirection.WITHDRAW, 3_000L, 1L)
        val before = futures.transfers.value
        val cashBefore = cashWriter.entries.value

        val id = pastBuyBack(day, 1_000L, null)
        delete(id)

        assertTrue(transfers.items.value.isEmpty())
        assertEquals(before, futures.transfers.value)
        assertEquals(cashBefore, cashWriter.entries.value)
    }

    @Test
    fun `改別的期貨出金 不連動的買回不會跟著改`() = runTest {
        recordFutures(day, FuturesCashTransferDirection.WITHDRAW, 3_000L, 1L)
        pastBuyBack(day, 1_000L, null)
        val withdrawal = futures.transfers.value.single()
        updateFutures(withdrawal.id, LocalDate(2026, 12, 18), 4_000L, 1L, withdrawal.note, isShortProfit = false)

        val buyBack = transfers.items.value.single()
        assertEquals(day, buyBack.date)
        assertEquals(1_000L, buyBack.amount)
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
}
