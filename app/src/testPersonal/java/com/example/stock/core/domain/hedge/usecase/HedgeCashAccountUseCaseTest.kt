package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.fake.HedgeTestEnvironment
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.SpotAccount
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 卡 29：現金帳戶勾選與備用金池（架構 5.10、6.9、10.6b） */
class HedgeCashAccountUseCaseTest {

    private val env = HedgeTestEnvironment()
    private val observeRows = ObserveHedgeCashAccountsUseCase(env.spot, env.cashAccountConfigs)
    private val update = UpdateHedgeCashAccountConfigUseCase(env.spot, env.cashAccountConfigs)

    private fun setUpAccounts() {
        env.spot.accounts.value = listOf(
            SpotAccount(1L, "長期", "TWD", cashManagementEnabled = true),
            SpotAccount(2L, "波段", "TWD", cashManagementEnabled = true),
            SpotAccount(3L, "美股", "USD", cashManagementEnabled = true),
            SpotAccount(4L, "沒開現金", "TWD", cashManagementEnabled = false)
        )
        env.spot.cashBalances.value = mapOf(
            1L to BigDecimal(50_000), 2L to BigDecimal(30_000), 3L to BigDecimal(1_000)
        )
    }

    @Test
    fun `勾選與取消勾選後 週檢視頁的現金合計與總池即時變動`() = runTest {
        setUpAccounts()
        env.marginRecords.add(MarginRecord(date = LocalDate(2026, 11, 21), equity = 95_000L, originalMarginTotal = 30_000L))

        update(1L, true)
        val afterCheck = env.observeOverview().first().reservePool!!
        assertEquals(50_000L, afterCheck.cashTotal)
        assertEquals(145_000L, afterCheck.pool)
        assertTrue(afterCheck.hasCashAccount)

        update(2L, true)
        assertEquals(80_000L, env.observeOverview().first().reservePool!!.cashTotal)

        update(1L, false)
        assertEquals(30_000L, env.observeOverview().first().reservePool!!.cashTotal)
    }

    @Test
    fun `沒有勾選任何帳戶 現金合計 0 並標示`() = runTest {
        setUpAccounts()

        val pool = env.observeOverview().first().reservePool!!

        assertEquals(0L, pool.cashTotal)
        assertEquals(false, pool.hasCashAccount)
    }

    @Test
    fun `非新台幣與沒開現金管理的帳戶不能勾 可以取消`() = runTest {
        setUpAccounts()

        val usd = runCatching { update(3L, true) }.exceptionOrNull()
        val noCash = runCatching { update(4L, true) }.exceptionOrNull()
        update(3L, false)

        assertTrue(usd is HedgeInputException)
        assertTrue(noCash is HedgeInputException)
        assertTrue(observeRows().first().none { it.included })
    }

    @Test
    fun `現金帳戶清單 列出所有帳戶與目前現金`() = runTest {
        setUpAccounts()
        update(1L, true)

        val rows = observeRows().first().associateBy { it.accountId }

        assertEquals(4, rows.size)
        assertTrue(rows.getValue(1L).included)
        assertEquals(BigDecimal(30_000), rows.getValue(2L).cashBalance)
        assertEquals(null, rows.getValue(4L).cashBalance)
    }
}
