package com.example.stock.core.domain

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import kotlinx.coroutines.delay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test

class DeleteAccountUseCaseTest {

    private val remover = mockk<AccountRemover>(relaxed = true)

    @Test
    fun `刪除帳戶後以帳戶 id 呼叫每一個 hook`() = runTest {
        val first = mockk<AccountDeletionHook>(relaxed = true)
        val second = mockk<AccountDeletionHook>(relaxed = true)

        DeleteAccountUseCase(remover, setOf(first, second))(7L)

        coVerify(exactly = 1) { remover.removeAccount(7L) }
        coVerify(exactly = 1) { first.onAccountDeleted(7L) }
        coVerify(exactly = 1) { second.onAccountDeleted(7L) }
    }

    @Test
    fun `先刪除核心的帳戶 成功後才呼叫 hook`() = runTest {
        val hook = mockk<AccountDeletionHook>(relaxed = true)

        DeleteAccountUseCase(remover, setOf(hook))(7L)

        coVerifyOrder {
            remover.removeAccount(7L)
            hook.onAccountDeleted(7L)
        }
    }

    @Test
    fun `核心刪除失敗時不呼叫 hook`() = runTest {
        val hook = mockk<AccountDeletionHook>(relaxed = true)
        coEvery { remover.removeAccount(7L) } throws IllegalStateException("刪除失敗")

        val error = runCatching { DeleteAccountUseCase(remover, setOf(hook))(7L) }.exceptionOrNull()

        assertTrue(error is IllegalStateException)
        coVerify(exactly = 0) { hook.onAccountDeleted(any()) }
    }

    @Test
    fun `某個 hook 失敗時不擋刪除 其他 hook 照常執行`() = runTest {
        val failing = mockk<AccountDeletionHook>()
        val healthy = mockk<AccountDeletionHook>(relaxed = true)
        coEvery { failing.onAccountDeleted(7L) } throws IllegalStateException("hedge.db 開不起來")

        // LinkedHashSet 會照加入的順序走訪，確保失敗的那個排在前面
        val error = runCatching {
            DeleteAccountUseCase(remover, linkedSetOf(failing, healthy))(7L)
        }.exceptionOrNull()

        assertTrue(error == null)
        coVerify(exactly = 1) { remover.removeAccount(7L) }
        coVerify(exactly = 1) { healthy.onAccountDeleted(7L) }
    }

    @Test
    fun `沒有任何 hook 時照常刪除`() = runTest {
        DeleteAccountUseCase(remover, emptySet())(7L)

        coVerify(exactly = 1) { remover.removeAccount(7L) }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `呼叫端在刪除途中被取消 hook 仍然全部執行完`() = runTest {
        val slow = mockk<AccountDeletionHook>()
        val after = mockk<AccountDeletionHook>(relaxed = true)
        coEvery { slow.onAccountDeleted(7L) } coAnswers { delay(1_000) }

        // 模擬 ViewModel 的 scope：刪除進行到一半時離開畫面
        val job = launch { DeleteAccountUseCase(remover, linkedSetOf(slow, after))(7L) }
        advanceTimeBy(10)
        job.cancel()
        advanceUntilIdle()

        coVerify(exactly = 1) { remover.removeAccount(7L) }
        coVerify(exactly = 1) { after.onAccountDeleted(7L) }
    }
}
