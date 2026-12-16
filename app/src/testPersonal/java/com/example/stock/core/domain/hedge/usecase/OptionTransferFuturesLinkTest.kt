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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 2026-12-16（Ricky）：可花／撥捐款勾「同時記期貨出金」時，和一般期貨出金成對記錄、成對刪除、改出金時跟著改 */
class OptionTransferFuturesLinkTest {

    private val env = HedgeTestEnvironment()
    private val cashWriter = FakeCoreCashTransferWriter(env.spot)
    private val futures = FakeFuturesCashTransferRepository()
    private val options = FakeOptionIncomeTransferRepository()
    private val validator = FuturesCashTransferValidator(env.spot, env.cashAccountConfigs)
    private val preview = PreviewShortProfitRewardUseCase(env.rules)
    private val recordFutures = RecordFuturesCashTransferUseCase(validator, cashWriter, futures, preview)
    private val updateFutures = UpdateFuturesCashTransferUseCase(validator, cashWriter, futures, preview, options)
    private val deleteFutures = DeleteFuturesCashTransferUseCase(cashWriter, futures, options)
    private val observeFutures = ObserveFuturesCashTransfersUseCase(futures, env.spot, cashWriter, options)
    private val add = AddOptionIncomeTransferUseCase(options, recordFutures, deleteFutures)
    private val deleteOption = DeleteOptionIncomeTransferUseCase(FakeCoreSpotBuyWriter(estimatedFee = 0L), options, deleteFutures)

    private val day = LocalDate(2026, 12, 16)

    @Before
    fun setUp() {
        env.spot.accounts.value = listOf(SpotAccount(1L, "A", "TWD", cashManagementEnabled = true))
        env.spot.cashBalances.value = mapOf(1L to BigDecimal(50_000))
        env.cashAccountConfigs.configs.value = listOf(HedgeCashAccountConfig(1L, true))
    }

    private fun spend(amount: Long = 3_000L, kind: OptionIncomeTransferKind = OptionIncomeTransferKind.SPEND, note: String = "") =
        OptionIncomeTransfer(date = day, kind = kind, amount = amount, note = note)

    @Test
    fun `勾同時記期貨出金 多一筆一般出金 全額進現金帳戶 兩筆互相記住`() = runTest {
        add(spend(note = "吃飯"), futuresWithdrawalAccountId = 1L)

        val withdrawal = futures.transfers.value.single()
        assertEquals(FuturesCashTransferDirection.WITHDRAW, withdrawal.direction)
        assertEquals(day, withdrawal.date)
        assertEquals(3_000L, withdrawal.amount)
        assertEquals(0L, withdrawal.rewardAmount)
        assertEquals(3_000L, cashWriter.entries.value.values.single().amount)
        assertEquals("收租可花：吃飯", withdrawal.note)
        assertEquals(withdrawal.id, options.items.value.single().futuresTransferId)

        val row = observeFutures().first().single()
        assertEquals(OptionIncomeTransferKind.SPEND, row.linkedOptionKind)
    }

    @Test
    fun `撥捐款也能連動 沒勾就只記收租那筆`() = runTest {
        add(spend(amount = 300L, kind = OptionIncomeTransferKind.DONATE), futuresWithdrawalAccountId = 1L)
        assertEquals("收租撥捐款", futures.transfers.value.single().note)

        add(spend(amount = 500L))
        assertEquals(1, futures.transfers.value.size)
        assertNull(options.items.value.first { it.amount == 500L }.futuresTransferId)
    }

    @Test
    fun `收租那筆寫入失敗 剛記的出金和現金那筆都取消`() = runTest {
        options.failOnAdd = true
        val error = try {
            add(spend(), futuresWithdrawalAccountId = 1L)
            null
        } catch (e: HedgeInputException) {
            e
        }
        assertTrue(error != null)
        assertTrue(futures.transfers.value.isEmpty())
        assertTrue(cashWriter.entries.value.isEmpty())
    }

    @Test
    fun `刪可花 連動的出金和現金那筆一起刪`() = runTest {
        val id = add(spend(), futuresWithdrawalAccountId = 1L)
        deleteOption(id)
        assertTrue(options.items.value.isEmpty())
        assertTrue(futures.transfers.value.isEmpty())
        assertTrue(cashWriter.entries.value.isEmpty())
    }

    @Test
    fun `在期貨出入金刪連動的出金 收租那筆一起刪`() = runTest {
        add(spend(), futuresWithdrawalAccountId = 1L)
        deleteFutures(futures.transfers.value.single().id)
        assertTrue(options.items.value.isEmpty())
        assertTrue(cashWriter.entries.value.isEmpty())
    }

    @Test
    fun `改連動出金的日期和金額 收租那筆跟著改`() = runTest {
        add(spend(), futuresWithdrawalAccountId = 1L)
        val withdrawal = futures.transfers.value.single()
        val newDay = LocalDate(2026, 12, 17)

        updateFutures(withdrawal.id, newDay, 2_500L, 1L, withdrawal.note)

        val option = options.items.value.single()
        assertEquals(newDay, option.date)
        assertEquals(2_500L, option.amount)
    }
}
