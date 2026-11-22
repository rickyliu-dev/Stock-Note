package com.example.stock.core.data.hedge

import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

class HedgeAccountDeletionHookTest {

    private val dao = mockk<HedgeSymbolConfigDao>(relaxed = true)
    private val cashDao = mockk<HedgeCashAccountConfigDao>(relaxed = true)
    private val hook = HedgeAccountDeletionHook(dao, cashDao)

    @Test
    fun `帳戶刪除後呼叫 DAO 刪除該帳戶的全部避險標的設定`() = runTest {
        hook.onAccountDeleted(7L)

        coVerify(exactly = 1) { dao.deleteByAccount(7L) }
    }

    @Test
    fun `只刪被刪除的那個帳戶 不會動到其他帳戶或單筆刪除`() = runTest {
        hook.onAccountDeleted(7L)

        coVerify(exactly = 0) { dao.deleteByAccount(neq(7L)) }
        coVerify(exactly = 0) { dao.delete(any(), any()) }
    }

    @Test
    fun `帳戶刪除後也刪掉該帳戶的現金帳戶設定 卡29`() = runTest {
        hook.onAccountDeleted(7L)

        coVerify(exactly = 1) { cashDao.deleteByAccount(7L) }
        coVerify(exactly = 0) { cashDao.deleteByAccount(neq(7L)) }
    }
}
