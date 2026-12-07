package com.example.stock.core.data.repository

import com.example.stock.core.domain.model.Account
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test
import com.example.stock.core.domain.repository.TransactionRepository

class AccountRemoverImplTest {

    private val repository = mockk<TransactionRepository>(relaxed = true)
    private val remover = AccountRemoverImpl(repository)

    @Test
    fun `依 id 取出帳戶後用原本的 deleteAccount 刪除`() = runTest {
        val account = Account(id = 7L, name = "波段")
        coEvery { repository.getAccountById(7L) } returns account

        remover.removeAccount(7L)

        coVerify(exactly = 1) { repository.deleteAccount(account) }
    }

    @Test
    fun `帳戶不存在時不呼叫刪除`() = runTest {
        coEvery { repository.getAccountById(9L) } returns null

        remover.removeAccount(9L)

        coVerify(exactly = 0) { repository.deleteAccount(any()) }
    }
}
