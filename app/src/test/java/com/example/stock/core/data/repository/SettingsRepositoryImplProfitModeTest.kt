package com.example.stock.core.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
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

/** 累積／庫存損益模式存在 DataStore：每個帳戶各記一份，重開 App 後保留 */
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
    fun `每個帳戶各記各的 切換帳戶就換成那個帳戶上次選的`() = runTest {
        val job = Job()
        val repository = SettingsRepositoryImpl(context, createDataStore(File(tempFolder.root, "b.preferences_pb"), job))

        repository.setCumulativeProfitMode(accountId = 1L, cumulative = false)
        repository.setCumulativeProfitMode(accountId = 2L, cumulative = true)

        repository.setCurrentAccountId(1L)
        assertEquals(false, repository.cumulativeProfitModeFlow.first())
        repository.setCurrentAccountId(2L)
        assertEquals(true, repository.cumulativeProfitModeFlow.first())
        repository.setCurrentAccountId(1L)
        assertEquals(false, repository.cumulativeProfitModeFlow.first())

        job.cancelAndJoin()
    }

    @Test
    fun `更新前共用的設定給還沒切換過的帳戶當預設 切換一個帳戶不影響其他帳戶`() = runTest {
        val job = Job()
        val dataStore = createDataStore(File(tempFolder.root, "c.preferences_pb"), job)
        // 更新前：全部帳戶共用，最後停在庫存損益
        dataStore.edit { it[SettingsRepositoryImpl.CUMULATIVE_PROFIT_MODE] = false }
        val repository = SettingsRepositoryImpl(context, dataStore)

        assertEquals(false, repository.accountProfitModesFlow.first().isCumulative(1L))
        assertEquals(false, repository.accountProfitModesFlow.first().isCumulative(2L))

        repository.setCumulativeProfitMode(accountId = 2L, cumulative = true)

        assertEquals(false, repository.accountProfitModesFlow.first().isCumulative(1L))
        assertEquals(true, repository.accountProfitModesFlow.first().isCumulative(2L))

        job.cancelAndJoin()
    }

    @Test
    fun `重新建立 DataStore 後各帳戶仍是自己的模式`() = runTest {
        val file = File(tempFolder.root, "d.preferences_pb")

        val firstJob = Job()
        val first = SettingsRepositoryImpl(context, createDataStore(file, firstJob))
        first.setCumulativeProfitMode(accountId = 1L, cumulative = false)
        first.setCumulativeProfitMode(accountId = 2L, cumulative = true)
        firstJob.cancelAndJoin()

        // 模擬重開 App：同一個檔案、新的 DataStore
        val secondJob = Job()
        val modes = SettingsRepositoryImpl(context, createDataStore(file, secondJob)).accountProfitModesFlow.first()

        assertEquals(false, modes.isCumulative(1L))
        assertEquals(true, modes.isCumulative(2L))

        secondJob.cancelAndJoin()
    }
}
