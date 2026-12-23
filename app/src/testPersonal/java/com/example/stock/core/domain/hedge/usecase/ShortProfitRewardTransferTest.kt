package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.FakeCoreCashTransferWriter
import com.example.stock.core.domain.hedge.fake.FakeFuturesCashTransferRepository
import com.example.stock.core.domain.hedge.fake.FakeOptionIncomeTransferRepository
import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.HedgeCashAccountConfig
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.SpotAccount
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 說明書 v0.11：空單取利出金自動分配 X% 自我獎勵（獎勵帳戶不進現金帳戶，不算進備用金池） */
class ShortProfitRewardTransferTest {

    private val env = HedgeTestEnvironment()
    private val writer = FakeCoreCashTransferWriter(env.spot)
    private val transfers = FakeFuturesCashTransferRepository()
    private val optionTransfers = FakeOptionIncomeTransferRepository()
    private val validator = FuturesCashTransferValidator(env.spot, env.cashAccountConfigs)
    private val preview = PreviewShortProfitRewardUseCase(env.rules)
    private val record = RecordFuturesCashTransferUseCase(validator, writer, transfers, preview)
    private val update = UpdateFuturesCashTransferUseCase(validator, writer, transfers, preview, optionTransfers)
    private val delete = DeleteFuturesCashTransferUseCase(writer, transfers, optionTransfers)
    private val observeRows = ObserveFuturesCashTransfersUseCase(transfers, env.spot, writer, optionTransfers)
    private val rewardBalance = ObserveShortProfitRewardBalanceUseCase(transfers)
    private val updateRules = UpdateHedgeRulesUseCase(env.rules, env.ratioPresets, env.withdrawPresets)

    // 過去的日期（12/11 那筆）
    private val pastDay = LocalDate(2026, 12, 11)

    @Before
    fun setUp() {
        env.spot.accounts.value = listOf(SpotAccount(1L, "A", "TWD", cashManagementEnabled = true))
        env.spot.cashBalances.value = mapOf(1L to BigDecimal(50_000))
        env.cashAccountConfigs.configs.value = listOf(HedgeCashAccountConfig(1L, true))
    }

    private fun setPct(pct: Long) {
        env.rules.rules.value = HedgeRules.DEFAULT.copy(shortProfitRewardPct = pct)
    }

    private fun cashOfA(): BigDecimal = env.spot.cashBalances.value.getValue(1L)

    @Test
    fun `過去日期的空單取利出金 10000 拆出 1000 獎勵 現金帳戶入金 9000`() = runTest {
        record(pastDay, FuturesCashTransferDirection.WITHDRAW, 10_000L, cashAccountId = 1L, isShortProfit = true)

        val saved = transfers.transfers.value.single()
        assertEquals(pastDay, saved.date)
        assertEquals(10_000L, saved.amount)            // 期貨帳戶出的是整筆
        assertEquals(1_000L, saved.rewardAmount)
        assertEquals(9_000L, saved.cashAmount)
        val core = writer.entries.value.values.single()
        assertEquals(9_000L, core.amount)
        assertEquals(pastDay, core.date)
        assertEquals(0, BigDecimal(59_000).compareTo(cashOfA()))   // 獎勵沒有進現金帳戶，備用金池只多 9,000
        assertEquals(1_000L, rewardBalance().first())
    }

    @Test
    fun `沒勾空單取利的出金不拆`() = runTest {
        record(pastDay, FuturesCashTransferDirection.WITHDRAW, 10_000L, cashAccountId = 1L, isShortProfit = false)

        assertEquals(0L, transfers.transfers.value.single().rewardAmount)
        assertEquals(10_000L, writer.entries.value.values.single().amount)
        assertEquals(0L, rewardBalance().first())
    }

    @Test
    fun `補回（入金）就算勾了也不拆`() = runTest {
        record(pastDay, FuturesCashTransferDirection.DEPOSIT, 10_000L, cashAccountId = 1L, isShortProfit = true)

        assertEquals(0L, transfers.transfers.value.single().rewardAmount)
        assertEquals(10_000L, writer.entries.value.values.single().amount)
    }

    @Test
    fun `X 是 0 時整筆回現金帳戶`() = runTest {
        setPct(0L)
        record(pastDay, FuturesCashTransferDirection.WITHDRAW, 10_000L, cashAccountId = 1L, isShortProfit = true)

        assertEquals(0L, transfers.transfers.value.single().rewardAmount)
        assertEquals(10_000L, writer.entries.value.values.single().amount)
    }

    @Test
    fun `X 是 100 時整筆進獎勵帳戶 不寫核心那筆 也不算核心交易已不存在`() = runTest {
        setPct(100L)
        record(pastDay, FuturesCashTransferDirection.WITHDRAW, 10_000L, cashAccountId = 1L, isShortProfit = true)

        val saved = transfers.transfers.value.single()
        assertEquals(10_000L, saved.rewardAmount)
        assertNull(saved.coreTransactionId)
        assertTrue(writer.entries.value.isEmpty())
        assertFalse(observeRows().first().single().isCoreTransactionMissing)
        assertEquals(10_000L, rewardBalance().first())
    }

    @Test
    fun `獎勵四捨五入到整數元`() = runTest {
        record(pastDay, FuturesCashTransferDirection.WITHDRAW, 12_345L, cashAccountId = 1L, isShortProfit = true)

        assertEquals(1_235L, transfers.transfers.value.single().rewardAmount)
        assertEquals(11_110L, writer.entries.value.values.single().amount)
    }

    @Test
    fun `修改金額 重新拆分 核心那筆跟著改`() = runTest {
        val id = record(pastDay, FuturesCashTransferDirection.WITHDRAW, 10_000L, cashAccountId = 1L, isShortProfit = true)

        update(id, pastDay, 20_000L, cashAccountId = 1L)   // 沒指定時維持空單取利

        val saved = transfers.transfers.value.single()
        assertEquals(2_000L, saved.rewardAmount)
        assertEquals(18_000L, writer.entries.value.values.single().amount)
        assertEquals(0, BigDecimal(68_000).compareTo(cashOfA()))
    }

    @Test
    fun `修改時取消空單取利 核心那筆改回整筆`() = runTest {
        val id = record(pastDay, FuturesCashTransferDirection.WITHDRAW, 10_000L, cashAccountId = 1L, isShortProfit = true)

        update(id, pastDay, 10_000L, cashAccountId = 1L, isShortProfit = false)

        assertEquals(0L, transfers.transfers.value.single().rewardAmount)
        assertEquals(10_000L, writer.entries.value.values.single().amount)
        assertEquals(0L, rewardBalance().first())
    }

    @Test
    fun `修改成全部進獎勵 刪掉核心那筆 再改回來會補一筆`() = runTest {
        val id = record(pastDay, FuturesCashTransferDirection.WITHDRAW, 10_000L, cashAccountId = 1L, isShortProfit = false)

        setPct(100L)
        update(id, pastDay, 10_000L, cashAccountId = 1L, isShortProfit = true)   // 這次才改成空單取利：用現在的 X
        assertNull(transfers.transfers.value.single().coreTransactionId)
        assertTrue(writer.entries.value.isEmpty())
        assertEquals(0, BigDecimal(50_000).compareTo(cashOfA()))

        update(id, pastDay, 10_000L, cashAccountId = 1L, isShortProfit = false)
        val saved = transfers.transfers.value.single()
        assertNotNull(saved.coreTransactionId)
        assertNull(saved.rewardPct)
        assertEquals(10_000L, writer.entries.value.getValue(saved.coreTransactionId!!).amount)
    }

    @Test
    fun `規則改 X 後 修改舊的還是用記錄當時的 X 新記的用新的`() = runTest {
        val id = record(pastDay, FuturesCashTransferDirection.WITHDRAW, 10_000L, cashAccountId = 1L, isShortProfit = true)
        assertEquals(10L, transfers.transfers.value.single().rewardPct)

        setPct(30L)
        update(id, LocalDate(2026, 12, 12), 10_000L, cashAccountId = 1L, note = "只改日期備註", isShortProfit = true)
        assertEquals(1_000L, transfers.transfers.value.single().rewardAmount)
        assertEquals(9_000L, writer.entries.value.values.single().amount)
        update(id, pastDay, 20_000L, cashAccountId = 1L)
        assertEquals(2_000L, transfers.transfers.value.single().rewardAmount)
        assertEquals(10L, transfers.transfers.value.single().rewardPct)

        val newId = record(pastDay, FuturesCashTransferDirection.WITHDRAW, 10_000L, cashAccountId = 1L, isShortProfit = true)
        assertEquals(3_000L, transfers.transfers.value.first { it.id == newId }.rewardAmount)
    }

    @Test
    fun `刪除空單取利出金 獎勵餘額跟著扣回`() = runTest {
        val id = record(pastDay, FuturesCashTransferDirection.WITHDRAW, 10_000L, cashAccountId = 1L, isShortProfit = true)
        record(pastDay, FuturesCashTransferDirection.WITHDRAW, 5_000L, cashAccountId = 1L, isShortProfit = true)
        assertEquals(1_500L, rewardBalance().first())

        delete(id)

        assertEquals(500L, rewardBalance().first())
        assertEquals(0, BigDecimal(54_500).compareTo(cashOfA()))
    }

    @Test
    fun `規則參數 X 只能 0 到 100`() = runTest {
        updateRules(HedgeRules.DEFAULT.copy(shortProfitRewardPct = 0L))
        updateRules(HedgeRules.DEFAULT.copy(shortProfitRewardPct = 100L))
        assertEquals(100L, env.rules.rules.value.shortProfitRewardPct)

        val error = try {
            updateRules(HedgeRules.DEFAULT.copy(shortProfitRewardPct = 101L))
            null
        } catch (e: HedgeInputException) {
            e
        }
        assertNotNull(error)
        assertEquals(10L, HedgeRules.DEFAULT.shortProfitRewardPct)
    }
}
