package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.TransferMarginPrefill
import com.example.stock.core.domain.hedge.fake.FakeCoreCashTransferWriter
import com.example.stock.core.domain.hedge.fake.FakeFuturesCashTransferRepository
import com.example.stock.core.domain.hedge.fake.FakeOptionIncomeTransferRepository
import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.HedgeCashAccountConfig
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.MarginRecord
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

/** 卡 56：期貨出入金紀錄與核心現金帳戶成對寫入（預期值來自任務卡 56 的已知答案，架構 10.6c） */
class FuturesCashTransferUseCaseTest {

    private val env = HedgeTestEnvironment()
    private val writer = FakeCoreCashTransferWriter(env.spot)
    private val transfers = FakeFuturesCashTransferRepository()
    private val optionTransfers = FakeOptionIncomeTransferRepository()
    private val validator = FuturesCashTransferValidator(env.spot, env.cashAccountConfigs)
    private val record = RecordFuturesCashTransferUseCase(validator, writer, transfers, PreviewShortProfitRewardUseCase(env.rules))
    private val update = UpdateFuturesCashTransferUseCase(validator, writer, transfers, PreviewShortProfitRewardUseCase(env.rules), optionTransfers)
    private val delete = DeleteFuturesCashTransferUseCase(writer, transfers, optionTransfers)
    private val observeRows = ObserveFuturesCashTransfersUseCase(transfers, env.spot, writer, optionTransfers)
    private val defaultAccount = GetDefaultTransferAccountUseCase(env.spot, env.cashAccountConfigs, transfers)
    private val addMarginRecord = AddMarginRecordUseCase(env.marginRecords, env.equityDrivers)

    private val day = LocalDate(2026, 12, 10)

    @Before
    fun setUp() {
        env.spot.accounts.value = listOf(
            SpotAccount(1L, "A", "TWD", cashManagementEnabled = true),
            SpotAccount(2L, "B", "TWD", cashManagementEnabled = true),
            SpotAccount(3L, "C", "USD", cashManagementEnabled = true),
            SpotAccount(4L, "D", "TWD", cashManagementEnabled = false)
        )
        env.spot.cashBalances.value = mapOf(1L to BigDecimal(50_000), 2L to BigDecimal(30_000), 3L to BigDecimal(1_000))
        selectAccounts(listOf(1L))
    }

    private fun selectAccounts(accountIds: List<Long>) {
        env.cashAccountConfigs.configs.value = accountIds.map { HedgeCashAccountConfig(it, true) }
    }

    private suspend fun errorOf(block: suspend () -> Unit): HedgeInputException? =
        try {
            block()
            null
        } catch (e: HedgeInputException) {
            e
        }

    @Test
    fun `記錄出金 核心多一筆入金 hedge 記下核心 id`() = runTest {
        record(day, FuturesCashTransferDirection.WITHDRAW, 30_000L, cashAccountId = 1L)

        val (coreId, entry) = writer.entries.value.entries.single().toPair()
        assertEquals(FuturesCashTransferDirection.WITHDRAW, entry.direction)
        assertEquals(30_000L, entry.amount)
        assertEquals(1L, entry.accountId)
        val saved = transfers.transfers.value.single()
        assertEquals(FuturesCashTransferDirection.WITHDRAW, saved.direction)
        assertEquals(30_000L, saved.amount)
        assertEquals(coreId, saved.coreTransactionId)
    }

    @Test
    fun `記錄補回 核心多一筆出金`() = runTest {
        record(day, FuturesCashTransferDirection.DEPOSIT, 30_001L, cashAccountId = 1L)

        assertEquals(FuturesCashTransferDirection.DEPOSIT, writer.entries.value.values.single().direction)
        assertEquals(30_001L, transfers.transfers.value.single().amount)
    }

    @Test
    fun `核心寫入失敗 hedge 沒有新紀錄`() = runTest {
        writer.failOnInsert = true

        assertNotNull(errorOf { record(day, FuturesCashTransferDirection.WITHDRAW, 30_000L, 1L) })
        assertTrue(transfers.transfers.value.isEmpty())
    }

    @Test
    fun `hedge 寫入失敗 核心那筆被刪掉 兩邊都沒有`() = runTest {
        transfers.failOnAdd = true

        assertNotNull(errorOf { record(day, FuturesCashTransferDirection.WITHDRAW, 30_000L, 1L) })
        assertTrue(writer.entries.value.isEmpty())
        assertTrue(transfers.transfers.value.isEmpty())
        assertEquals(BigDecimal(50_000), env.spot.cashBalances.value[1L])
    }

    @Test
    fun `金額 0 或負數 兩邊都不寫`() = runTest {
        assertNotNull(errorOf { record(day, FuturesCashTransferDirection.WITHDRAW, 0L, 1L) })
        assertNotNull(errorOf { record(day, FuturesCashTransferDirection.WITHDRAW, -1L, 1L) })
        assertTrue(writer.entries.value.isEmpty())
        assertTrue(transfers.transfers.value.isEmpty())
    }

    @Test
    fun `帳戶沒勾選 沒開現金管理 USD 都不能用`() = runTest {
        selectAccounts(listOf(1L, 3L, 4L)) // 3 是 USD、4 沒開現金管理，勾了也不算
        listOf(2L, 3L, 4L).forEach { accountId ->
            assertNotNull(errorOf { record(day, FuturesCashTransferDirection.WITHDRAW, 1_000L, accountId) })
        }
        assertTrue(writer.entries.value.isEmpty())
        assertTrue(transfers.transfers.value.isEmpty())
    }

    @Test
    fun `修改金額與日期 核心那筆跟著改`() = runTest {
        val id = record(day, FuturesCashTransferDirection.WITHDRAW, 30_000L, 1L)

        update(id, date = LocalDate(2026, 12, 9), amount = 25_000L, cashAccountId = 1L)

        val entry = writer.entries.value.values.single()
        assertEquals(25_000L, entry.amount)
        assertEquals(LocalDate(2026, 12, 9), entry.date)
        assertEquals(25_000L, transfers.transfers.value.single().amount)
        assertEquals(BigDecimal(75_000), env.spot.cashBalances.value[1L])
    }

    @Test
    fun `刪除 兩邊都刪`() = runTest {
        val id = record(day, FuturesCashTransferDirection.WITHDRAW, 30_000L, 1L)

        delete(id)

        assertTrue(writer.entries.value.isEmpty())
        assertTrue(transfers.transfers.value.isEmpty())
    }

    @Test
    fun `核心那筆被手動刪掉 清單標示已不存在 刪除 hedge 紀錄不報錯`() = runTest {
        val id = record(day, FuturesCashTransferDirection.WITHDRAW, 30_000L, 1L)
        writer.delete(transfers.transfers.value.single().coreTransactionId!!)

        assertTrue(observeRows().first().single().isCoreTransactionMissing)
        delete(id)
        assertTrue(transfers.transfers.value.isEmpty())
    }

    @Test
    fun `預設帳戶 只勾一個時帶入那個`() = runTest {
        assertEquals(1L, defaultAccount())
    }

    @Test
    fun `預設帳戶 勾多個時帶入最新一筆紀錄的帳戶`() = runTest {
        selectAccounts(listOf(1L, 2L))
        record(LocalDate(2026, 12, 1), FuturesCashTransferDirection.WITHDRAW, 1_000L, 1L)
        record(day, FuturesCashTransferDirection.WITHDRAW, 1_000L, 2L)

        assertEquals(2L, defaultAccount())
    }

    @Test
    fun `預設帳戶 勾多個又沒有紀錄時不帶入`() = runTest {
        selectAccounts(listOf(1L, 2L))

        assertNull(defaultAccount())
    }

    @Test
    fun `記錄出金後備用金池的現金合計跟著變`() = runTest {
        record(day, FuturesCashTransferDirection.WITHDRAW, 30_000L, 1L)

        assertEquals(80_000L, env.observeOverview().first().reservePool!!.cashTotal)
    }

    @Test
    fun `維持率預設值 出金後權益減掉出金金額`() {
        val latest = MarginRecord(date = LocalDate(2026, 12, 3), equity = 120_000L, originalMarginTotal = 30_000L)

        val prefill = TransferMarginPrefill.prefill(latest, FuturesCashTransferDirection.WITHDRAW, 30_000L, day)!!

        assertEquals(90_000L, prefill.equity)
        assertEquals(30_000L, prefill.originalMarginTotal)
        assertEquals(day, prefill.date)
    }

    @Test
    fun `維持率預設值 補回後權益加上入金金額`() {
        val latest = MarginRecord(date = LocalDate(2026, 12, 3), equity = 59_999L, originalMarginTotal = 30_000L)

        assertEquals(90_000L, TransferMarginPrefill.prefill(latest, FuturesCashTransferDirection.DEPOSIT, 30_001L, day)!!.equity)
    }

    @Test
    fun `維持率預設值 沒有紀錄時不跳`() {
        assertNull(TransferMarginPrefill.prefill(null, FuturesCashTransferDirection.WITHDRAW, 30_000L, day))
    }

    @Test
    fun `出金並接受更新維持率後 總池不變`() = runTest {
        env.marginRecords.add(MarginRecord(date = LocalDate(2026, 12, 3), equity = 120_000L, originalMarginTotal = 30_000L))
        assertEquals(170_000L, env.observeOverview().first().reservePool!!.pool)

        record(day, FuturesCashTransferDirection.WITHDRAW, 30_000L, 1L)
        val latest = env.observeOverview().first().latestMargin
        val prefill = TransferMarginPrefill.prefill(latest, FuturesCashTransferDirection.WITHDRAW, 30_000L, day)!!
        addMarginRecord(prefill.date, prefill.equity, prefill.originalMarginTotal)

        val pool = env.observeOverview().first().reservePool!!
        assertEquals(90_000L, pool.equity)
        assertEquals(80_000L, pool.cashTotal)
        assertEquals(170_000L, pool.pool)
    }

    @Test
    fun `核心刪除帳戶後出入金紀錄還在 標示帳戶已刪除`() = runTest {
        record(day, FuturesCashTransferDirection.WITHDRAW, 30_000L, 1L)

        env.spot.accounts.value = env.spot.accounts.value.filterNot { it.id == 1L }

        val row = observeRows().first().single()
        assertTrue(row.isAccountDeleted)
        assertEquals(30_000L, row.transfer.amount)
        assertFalse(transfers.transfers.value.isEmpty())
    }
}
