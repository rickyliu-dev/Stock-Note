package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.HedgeCashBalance
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 輔助 A：hedge_cash_balance 表（HedgeDatabase v4） */
class HedgeCashBalanceRepositoryImplTest {

    private val dao = mockk<HedgeCashBalanceDao>(relaxed = true)
    private val repo = HedgeCashBalanceRepositoryImpl(dao)
    private val time = Instant.fromEpochMilliseconds(1_795_000_000_000L)

    @Test
    fun `沒有資料列時回傳 null`() = runTest {
        every { dao.observe() } returns flowOf(null)

        assertNull(repo.observe().first())
    }

    @Test
    fun `儲存時寫入固定的那一列 id 等於 1 讀回來相同`() = runTest {
        val entity = HedgeCashBalanceEntity(id = 1L, demandDeposit = 20_000L, shortProfitUnspent = 10_000L, updatedAt = time.toEpochMilliseconds())
        every { dao.observe() } returns flowOf(entity)

        repo.save(HedgeCashBalance(20_000L, 10_000L, time))

        coVerify(exactly = 1) { dao.upsert(entity) }
        assertEquals(HedgeCashBalance(20_000L, 10_000L, time), repo.observe().first())
    }
}
