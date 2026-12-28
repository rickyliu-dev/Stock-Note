package com.example.stock.core.util

import com.example.stock.core.data.TaiwanFinancialCalculator
import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.model.Account
import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.GoogleDriveAccount
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.positionfile.BuildPositionRowsUseCase
import com.example.stock.core.domain.positionfile.PositionFileAvailability
import com.example.stock.core.domain.positionfile.PositionFileSettings
import com.example.stock.core.domain.positionfile.PositionFileSettingsRepository
import com.example.stock.core.domain.positionfile.PositionFileStore
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.repository.TransactionRepository
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 部位檔跟著備份同步：只寫選的那個帳戶、換帳戶和關閉會清掉舊的、任何失敗都不丟例外 */
class PositionFileSyncTest {

    private class FakeSettings(initial: PositionFileSettings) : PositionFileSettingsRepository {
        override val settings = MutableStateFlow(initial)
        override suspend fun selectAccount(accountId: Long?) =
            settings.update { it.copy(accountId = accountId, updatedAt = null) }
        override suspend fun clearDeletedAccount(accountId: Long) = selectAccount(null)
        override suspend fun markRemoteFileMayExist() = settings.update { it.copy(remoteFileMayExist = true) }
        override suspend fun markUpdated(accountId: Long, at: Instant) = settings.update { it.copy(updatedAt = at) }
        override suspend fun markRemoteFileRemoved() = settings.update { it.copy(remoteFileMayExist = false) }
    }

    private class FakeStore : PositionFileStore {
        var file: Pair<Long, String>? = null
        var error: Exception? = null
        val tokens = mutableListOf<String>()

        override suspend fun write(accessToken: String, accountId: Long, content: String) {
            tokens += accessToken
            error?.let { throw it }
            file = accountId to content
        }

        override suspend fun delete(accessToken: String) {
            tokens += accessToken
            error?.let { throw it }
            file = null
        }
    }

    private val store = FakeStore()
    private val driveManager = mockk<GoogleDriveManager> {
        coEvery { requestPositionFileAuthorization(any()) } returns DriveAuthResult.Granted("背景權杖")
    }
    private val transactions = mockk<TransactionRepository> {
        coEvery { getAccountById(any()) } returns null
        coEvery { getAccountById(1L) } returns Account(id = 1L, name = "測試甲")
        coEvery { getAccountById(2L) } returns Account(id = 2L, name = "測試乙")
        every { transactionsByAccount(1L) } returns flowOf(listOf(buy(1L, "0001")))
        every { transactionsByAccount(2L) } returns flowOf(listOf(buy(2L, "0002")))
    }

    private fun buy(accountId: Long, symbol: String) = TransactionItem(
        id = accountId, accountId = accountId, type = TransactionType.BUY, symbol = symbol, name = "測試", price = 10.0,
        shares = 1000, date = LocalDate(2026, 1, 5), fee = 0.0, note = "", dividend = 0.0, total = 0.0,
        participatingShares = 0
    )

    private fun sync(
        settings: FakeSettings,
        signedIn: Boolean = true,
        isAvailable: Boolean = true
    ) = PositionFileSync(
        availability = object : PositionFileAvailability { override val enabled = isAvailable },
        positionFileSettings = settings,
        settingsRepository = mockk<SettingsRepository> {
            every { googleDriveAccountFlow } returns
                flowOf(if (signedIn) GoogleDriveAccount("test@example.com", null) else null)
            every { costBasisMethodFlow } returns flowOf(CostBasisMethod.FIFO)
        },
        transactionRepository = transactions,
        buildPositionRows = BuildPositionRowsUseCase(GetStockInventoryUseCase(TaiwanFinancialCalculator())),
        googleDriveManager = driveManager,
        store = store,
        clock = Clock.System
    )

    @Test
    fun `沒選帳戶也沒有舊檔案時，連權限都不要`() = runTest {
        assertEquals(PositionFileSyncResult.Skipped, sync(FakeSettings(PositionFileSettings())).sync())
        coVerify(exactly = 0) { driveManager.requestPositionFileAuthorization(any()) }
    }

    @Test
    fun `Basic 不提供，就算設定裡有值也不動作`() = runTest {
        assertEquals(
            PositionFileSyncResult.Skipped,
            sync(FakeSettings(PositionFileSettings(accountId = 1L)), isAvailable = false).sync()
        )
        assertTrue(store.tokens.isEmpty())
    }

    @Test
    fun `只寫選的那個帳戶，換帳戶後只剩新帳戶`() = runTest {
        val settings = FakeSettings(PositionFileSettings(accountId = 1L))
        val sync = sync(settings)

        assertEquals(PositionFileSyncResult.Updated, sync.sync())
        assertEquals(1L, store.file?.first)
        assertTrue(store.file!!.second.contains("0001,測試,1000,10.00,2026-01-05"))
        assertFalse(store.file!!.second.contains("0002"))
        assertTrue(settings.settings.value.remoteFileMayExist)
        assertTrue(settings.settings.value.updatedAt != null)

        settings.selectAccount(2L)
        assertEquals(PositionFileSyncResult.Updated, sync.sync())
        assertEquals(2L, store.file?.first)
        assertFalse(store.file!!.second.contains("0001"))
    }

    @Test
    fun `畫面上剛拿到的權杖直接用，不再要一次`() = runTest {
        sync(FakeSettings(PositionFileSettings(accountId = 1L))).sync("畫面權杖")
        assertEquals(listOf("畫面權杖"), store.tokens)
        coVerify(exactly = 0) { driveManager.requestPositionFileAuthorization(any()) }
    }

    @Test
    fun `關閉後刪掉雲端的檔案`() = runTest {
        store.file = 1L to "舊內容"
        val settings = FakeSettings(PositionFileSettings(accountId = null, remoteFileMayExist = true))

        assertEquals(PositionFileSyncResult.Removed, sync(settings).sync())
        assertNull(store.file)
        assertFalse(settings.settings.value.remoteFileMayExist)
    }

    @Test
    fun `關閉時刪不掉會記著，下次再刪`() = runTest {
        store.file = 1L to "舊內容"
        store.error = IOException("沒網路")
        val settings = FakeSettings(PositionFileSettings(accountId = null, remoteFileMayExist = true))
        val sync = sync(settings)

        assertEquals(PositionFileSyncResult.RemovalPending, sync.sync())
        assertTrue(settings.settings.value.remoteFileMayExist)

        store.error = null
        assertEquals(PositionFileSyncResult.Removed, sync.sync())
        assertNull(store.file)
    }

    @Test
    fun `選的帳戶被刪除後，當作不上傳並清掉雲端檔案`() = runTest {
        store.file = 9L to "舊內容"
        val settings = FakeSettings(PositionFileSettings(accountId = 9L, remoteFileMayExist = true))

        assertEquals(PositionFileSyncResult.Removed, sync(settings).sync())
        assertNull(settings.settings.value.accountId)
        assertNull(store.file)
    }

    @Test
    fun `還沒同意權限或沒登入時略過，不動檔案`() = runTest {
        coEvery { driveManager.requestPositionFileAuthorization(any()) } returns
            DriveAuthResult.NeedsResolution(mockk())
        val selected = PositionFileSettings(accountId = 1L)

        assertEquals(PositionFileSyncResult.NeedsPermission, sync(FakeSettings(selected)).sync())
        assertEquals(PositionFileSyncResult.NeedsPermission, sync(FakeSettings(selected), signedIn = false).sync())
        assertTrue(store.tokens.isEmpty())
    }

    @Test
    fun `寫入或讀資料失敗只回傳 Failed，不丟例外，也不記更新時間`() = runTest {
        store.error = IOException("沒網路")
        val settings = FakeSettings(PositionFileSettings(accountId = 1L))
        assertEquals(PositionFileSyncResult.Failed("沒網路"), sync(settings).sync())
        assertNull(settings.settings.value.updatedAt)

        every { transactions.transactionsByAccount(1L) } returns flow { throw IllegalStateException("讀不到") }
        assertEquals(PositionFileSyncResult.Failed("讀不到"), sync(settings).sync())
    }

    @Test(expected = CancellationException::class)
    fun `工作被取消時照樣往外丟`() = runTest {
        store.error = CancellationException("取消")
        sync(FakeSettings(PositionFileSettings(accountId = 1L))).sync()
    }
}
