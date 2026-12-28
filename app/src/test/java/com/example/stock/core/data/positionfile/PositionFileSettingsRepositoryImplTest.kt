package com.example.stock.core.data.positionfile

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.stock.core.domain.positionfile.PositionFileSettings
import java.io.File
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class PositionFileSettingsRepositoryImplTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val at = Instant.ofEpochMilli(1_767_000_000_000)

    private fun withRepository(block: suspend (PositionFileSettingsRepositoryImpl) -> Unit) = runTest {
        val job = Job()
        val dataStore = PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) {
            File(tempFolder.root, "settings.preferences_pb")
        }
        block(PositionFileSettingsRepositoryImpl(dataStore))
        job.cancelAndJoin()
    }

    @Test
    fun `沒設定過就是不上傳`() = withRepository { repository ->
        assertEquals(PositionFileSettings(), repository.settings.first())
    }

    @Test
    fun `換帳戶會清掉上次更新時間，重選同一個不會`() = withRepository { repository ->
        repository.selectAccount(3L)
        repository.markRemoteFileMayExist()
        repository.markUpdated(3L, at)
        repository.selectAccount(3L)
        assertEquals(PositionFileSettings(3L, true, at), repository.settings.first())

        repository.selectAccount(4L)
        assertEquals(PositionFileSettings(4L, true, null), repository.settings.first())
    }

    @Test
    fun `關閉後還記得雲端可能有檔案，刪掉才清除`() = withRepository { repository ->
        repository.selectAccount(3L)
        repository.markRemoteFileMayExist()
        repository.selectAccount(null)
        assertEquals(PositionFileSettings(null, true, null), repository.settings.first())

        repository.markRemoteFileRemoved()
        assertEquals(PositionFileSettings(), repository.settings.first())
    }

    @Test
    fun `寫的途中改選別的帳戶，不會記成新帳戶的更新時間，也不會被清掉`() = withRepository { repository ->
        repository.selectAccount(4L)
        repository.markUpdated(3L, at)
        repository.clearDeletedAccount(3L)
        assertEquals(4L, repository.settings.first().accountId)
        assertNull(repository.settings.first().updatedAt)
    }
}
