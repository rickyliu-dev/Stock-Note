package com.example.stock.feature.home.asset

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.stock.core.data.model.AccountEntity
import com.example.stock.core.data.model.StockPriceEntity
import com.example.stock.core.data.model.Transaction
import com.example.stock.core.data.model.TransactionDao
import com.example.stock.core.data.repository.AssetHistoryStaleRepositoryImpl
import com.example.stock.core.data.repository.TransactionRepositoryImpl
import com.example.stock.core.domain.asset.AssetSnapshotValues
import com.example.stock.core.domain.asset.RecordTodayAssetSnapshotUseCase
import com.example.stock.core.domain.model.AssetSnapshot
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.repository.AssetHistoryRepository
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.util.AssetBackfillScheduler
import com.example.stock.core.util.AssetBackfillState
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/**
 * 從記交易、首頁寫今天的點，到隔天打開、按「重算走勢」整段走一遍（2027-01-01，使用者回報按了又出來）。
 * 交易、走勢點放在記憶體裡，其他都是正式的程式。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AssetRecomputeReminderFlowTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val dec29 = LocalDate(2026, 12, 29)
    private val dec30 = LocalDate(2026, 12, 30)
    private val dec31 = LocalDate(2026, 12, 31)
    private val jan1 = LocalDate(2027, 1, 1)

    @After
    fun tearDown() = Dispatchers.resetMain()

    // ---------- 當天記的交易 ----------

    @Test
    fun `當天新增 首頁重寫過今天的點 隔天打開不提醒`() = phone {
        at(dec31, 10)
        add(1L, dec31)
        homeRecords(1L)

        at(jan1, 14)
        assertNull(reminder())
    }

    @Test
    fun `每天都記交易 按過一次重算之後 隔天不會又出來`() = phone {
        putPoints(1L, dec29)
        at(dec30, 10)
        add(1L, dec29)
        homeRecords(1L)
        assertEquals(dec29, reminder())

        recompute()
        assertNull(reminder())

        at(dec31, 10)
        add(1L, dec31)
        homeRecords(1L)
        at(jan1, 14)
        homeRecords(1L)
        assertNull(reminder())
    }

    @Test
    fun `當天刪除和修改當天的交易 重寫過也不提醒`() = phone {
        at(dec31, 10)
        val kept = add(1L, dec31)
        val deleted = add(1L, dec31)
        transactions.deleteTransactionById(deleted)
        transactions.upsert(tx(kept, 1L, dec31, shares = 2000))
        homeRecords(1L)

        at(jan1, 14)
        assertNull(reminder())
    }

    @Test
    fun `當天記完 App 先關掉沒重寫 隔天要提醒 按一次就消失`() = phone {
        at(dec31, 10)
        homeRecords(1L)
        add(1L, dec31)

        at(jan1, 14)
        homeRecords(1L)
        assertEquals(dec31, reminder())

        recompute()
        assertNull(reminder())
        homeRecords(1L)
        assertNull(reminder())
    }

    @Test
    fun `重寫的數字是用改動前的交易算的 隔天還是要提醒`() = phone {
        at(dec31, 10)
        add(1L, dec31)
        val oldList = transactions.transactionsByAccount(1L).first()
        add(1L, dec31)
        homeRecords(1L, oldList)

        at(jan1, 14)
        assertEquals(dec31, reminder())
    }

    @Test
    fun `跨過午夜才寫點 昨天的交易還是要提醒`() = phone {
        at(dec31, 9)
        homeRecords(1L)
        at(dec31, 23, 59)
        add(1L, dec31)
        at(jan1, 0, 0)
        homeRecords(1L)

        assertEquals(dec31, reminder())
    }

    // ---------- 以前的交易 ----------

    @Test
    fun `補記 改日期 刪除以前的交易都要提醒 保留最早那天`() = phone {
        putPoints(1L, dec29, dec30, dec31)
        at(jan1, 10)
        val id = add(1L, dec31)
        homeRecords(1L)
        assertEquals(dec31, reminder())

        // 改日期：往前改到 12/30，再改回 12/31，中間影響過的那天要留著
        transactions.upsert(tx(id, 1L, dec30))
        homeRecords(1L)
        assertEquals(dec30, reminder())
        transactions.upsert(tx(id, 1L, dec31))
        homeRecords(1L)
        assertEquals(dec30, reminder())

        recompute()
        assertNull(reminder())

        putPoints(1L, dec30, dec31)
        transactions.deleteTransactionById(id)
        homeRecords(1L)
        assertEquals(dec31, reminder())
    }

    @Test
    fun `以前的提醒還沒按 又記當天的交易 日期不變`() = phone {
        putPoints(1L, dec30)
        at(dec31, 10)
        add(1L, dec30)
        add(1L, dec31)
        homeRecords(1L)

        at(jan1, 14)
        assertEquals(dec30, reminder())
    }

    // ---------- 按「重算走勢」 ----------

    @Test
    fun `剛記完當天的交易就按重算 沒等到重寫就關掉 隔天提醒當天`() = phone {
        putPoints(1L, dec30)
        at(dec31, 10)
        homeRecords(1L)
        add(1L, dec30)
        add(1L, dec31)
        recompute()
        assertNull(reminder())

        at(jan1, 14)
        assertEquals(dec31, reminder())
    }

    @Test
    fun `按重算只清過期的點 補回成功或失敗都不再提醒`() = phone {
        for (result in listOf(AssetBackfillState.Finished(1), AssetBackfillState.Failed)) {
            putPoints(1L, dec29, dec30, dec31)
            at(jan1, 14)
            add(1L, dec30)
            homeRecords(1L)
            recompute()
            assertEquals(listOf(dec29, jan1).map { it.toString() }, pointDates(1L))

            backfill.value = result
            assertEquals(result, backfillShown())
            // 補回的點，或是失敗後晚上才補的點
            putPoints(1L, dec30, dec31)
            assertNull(reminder())
        }
        verify(exactly = 2) { scheduler.startFullBackfill(1L) }
    }

    @Test
    fun `更新前留在手機上的舊記號 按一次就清掉`() = phone {
        dataStore.edit { it[stringPreferencesKey("asset_history_stale_from_1")] = "2026-12-31" }
        putPoints(1L, dec30, dec31)
        at(jan1, 14)
        homeRecords(1L)
        assertEquals(dec31, reminder())

        recompute()
        putPoints(1L, dec31)
        homeRecords(1L)
        assertNull(reminder())
    }

    // ---------- 不同帳戶 ----------

    @Test
    fun `不是首頁目前的帳戶 沒重寫就提醒 當天切過去重寫就不提醒`() = phone {
        at(dec31, 10)
        homeRecords(2L)
        add(1L, dec31)
        add(2L, dec31)
        homeRecords(1L)

        at(jan1, 14)
        assertNull(reminder())
        currentAccount.value = 2L
        assertEquals(dec31, reminder())

        // 按重算只影響目前的帳戶
        recompute()
        assertNull(reminder())

        at(jan1, 15)
        add(2L, jan1)
        homeRecords(1L)
        homeRecords(2L)
        at(LocalDate(2027, 1, 2), 9)
        assertNull(reminder())
    }

    // ---------- 測試用的手機 ----------

    private fun phone(block: suspend Phone.() -> Unit) = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        Phone(this, File(tempFolder.root, "s.preferences_pb")).block()
    }

    private fun tx(id: Long, accountId: Long, date: LocalDate, shares: Int = 1000) = TransactionItem(
        id = id, accountId = accountId, type = TransactionType.BUY, symbol = "0050", name = "測試",
        price = 100.0, shares = shares, date = date, fee = 0.0, note = "",
        dividend = 0.0, total = 100.0 * shares, participatingShares = 0
    )

    private inner class Phone(scope: TestScope, file: File) {
        private val background = CoroutineScope(scope.backgroundScope.coroutineContext + UnconfinedTestDispatcher(scope.testScheduler))
        private var now: Instant = Instant.DISTANT_PAST
        private val clock = object : Clock {
            override fun now(): Instant = this@Phone.now
        }

        val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(scope = background) { file }
        private val stale = AssetHistoryStaleRepositoryImpl(dataStore, clock)
        private val history = FakeHistory()
        val transactions = TransactionRepositoryImpl(FakeDao(), background, stale)
        private val record = RecordTodayAssetSnapshotUseCase(history, stale, transactions, clock)

        val currentAccount = MutableStateFlow(1L)
        val backfill = MutableStateFlow<AssetBackfillState>(AssetBackfillState.Idle)
        private val settings = mockk<SettingsRepository> { every { currentAccountIdFlow } returns currentAccount }
        val scheduler = mockk<AssetBackfillScheduler>(relaxed = true) { every { fullBackfillState } returns backfill }
        private var screen: Job? = null
        private lateinit var viewModel: AssetRecomputeReminderViewModel

        /** 到了這個時間，重新打開 App 看首頁 */
        fun at(date: LocalDate, hour: Int, minute: Int = 0) {
            now = LocalDateTime(date.year, date.monthNumber, date.dayOfMonth, hour, minute)
                .toInstant(TimeZone.currentSystemDefault())
            screen?.cancel()
            viewModel = AssetRecomputeReminderViewModel(settings, history, stale, scheduler, clock)
            screen = background.launch { viewModel.uiState.collect {} }
        }

        suspend fun add(accountId: Long, date: LocalDate): Long = transactions.insert(tx(0L, accountId, date))

        /** 首頁停 3 秒後寫今天的點 */
        suspend fun homeRecords(accountId: Long, list: List<TransactionItem>? = null) =
            record(accountId, AssetSnapshotValues(1.0, 0.0, 1.0), list ?: transactions.transactionsByAccount(accountId).first())

        /** 提醒卡寫的日期；null 代表卡片沒有出現 */
        fun reminder(): LocalDate? = viewModel.uiState.value.staleFrom

        fun backfillShown(): AssetBackfillState = viewModel.uiState.value.backfill

        fun recompute() = viewModel.recompute()

        suspend fun putPoints(accountId: Long, vararg dates: LocalDate) =
            dates.forEach { history.insertIfAbsent(accountId, it, 1.0, 0.0, 1.0) }

        suspend fun pointDates(accountId: Long): List<String> = history.snapshots(accountId).first().map { it.date }
    }

    private class FakeHistory : AssetHistoryRepository {
        private val points = MutableStateFlow<List<AssetSnapshot>>(emptyList())

        override fun snapshots(accountId: Long): Flow<List<AssetSnapshot>> =
            points.map { all -> all.filter { it.accountId == accountId }.sortedBy { it.date } }

        override suspend fun record(
            accountId: Long, date: LocalDate, totalAssets: Double, cashBalance: Double, investedCapital: Double?
        ) = points.update { all ->
            all.filterNot { it.accountId == accountId && it.date == date.toString() } +
                AssetSnapshot(accountId, date.toString(), totalAssets, cashBalance, investedCapital)
        }

        override suspend fun existingDates(accountId: Long): Set<String> = snapshots(accountId).first().map { it.date }.toSet()

        override suspend fun insertIfAbsent(
            accountId: Long, date: LocalDate, totalAssets: Double, cashBalance: Double, investedCapital: Double
        ): Boolean {
            if (date.toString() in existingDates(accountId)) return false
            record(accountId, date, totalAssets, cashBalance, investedCapital)
            return true
        }

        override suspend fun clear(accountId: Long) = points.update { all -> all.filterNot { it.accountId == accountId } }

        override suspend fun clearRange(accountId: Long, from: LocalDate, before: LocalDate) = points.update { all ->
            all.filterNot { it.accountId == accountId && it.date >= from.toString() && it.date < before.toString() }
        }
    }

    private class FakeDao : TransactionDao by mockk() {
        private val rows = MutableStateFlow<List<Transaction>>(emptyList())
        private var lastId = 0L

        override fun getAllAccounts(): Flow<List<AccountEntity>> =
            MutableStateFlow(listOf(AccountEntity(id = 1L, name = "長期投資", currency = "TWD")))

        override fun getAllTransactions(): Flow<List<Transaction>> = rows
        override fun getAllCachedPricesFlow() = MutableStateFlow(emptyList<StockPriceEntity>())
        override fun getTransactionsByAccount(accountId: Long): Flow<List<Transaction>> =
            rows.map { all -> all.filter { it.accountId == accountId } }

        override suspend fun getTransactionById(id: Long): Transaction? = rows.value.find { it.id == id }
        override suspend fun insertTransaction(transaction: Transaction): Long {
            lastId++
            rows.update { it + transaction.copy(id = lastId) }
            return lastId
        }

        override suspend fun upsertTransaction(transaction: Transaction) =
            rows.update { all -> all.filterNot { it.id == transaction.id } + transaction }

        override suspend fun deleteById(id: Long) = rows.update { all -> all.filterNot { it.id == id } }
    }
}
