package com.example.stock.core.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** 累積／庫存損益模式存在 DataStore：首頁與詳情頁共用，重開 App 後保留 */
class SettingsRepositoryImplProfitModeTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val context = mockk<Context>(relaxed = true)

    private fun createDataStore(file: File, job: Job): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = CoroutineScope(Dispatchers.IO + job)) { file }

    @Test
    fun `沒設定過時預設為累積模式`() = runTest {
        val job = Job()
        val repository = SettingsRepositoryImpl(context, createDataStore(File(tempFolder.root, "a.preferences_pb"), job))

        assertEquals(true, repository.cumulativeProfitModeFlow.first())

        job.cancelAndJoin()
    }

    @Test
    fun `切到庫存模式後重新建立 DataStore 仍是庫存模式`() = runTest {
        val file = File(tempFolder.root, "b.preferences_pb")

        val firstJob = Job()
        SettingsRepositoryImpl(context, createDataStore(file, firstJob)).setCumulativeProfitMode(false)
        firstJob.cancelAndJoin()

        // 模擬重開 App：同一個檔案、新的 DataStore
        val secondJob = Job()
        val reopened = SettingsRepositoryImpl(context, createDataStore(file, secondJob))

        assertEquals(false, reopened.cumulativeProfitModeFlow.first())

        secondJob.cancelAndJoin()
    }
}
