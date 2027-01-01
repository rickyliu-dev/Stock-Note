package com.example.stock.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.stock.core.domain.asset.AssetHistoryStaleRepository
import com.example.stock.core.domain.asset.AssetStaleMark
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Clock
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/**
 * 走勢過期記號存在核心的 user_settings DataStore，每個帳戶各自的 key（不動資料庫）。
 * 過期日期沿用原本的 key，更新前留下的記號照樣讀得到、清得掉。
 */
@Singleton
class AssetHistoryStaleRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    private val clock: Clock
) : AssetHistoryStaleRepository {

    override fun staleFrom(accountId: Long): Flow<LocalDate?> =
        dataStore.data
            .map { prefs -> prefs.mark(accountId)?.from }
            .distinctUntilChanged()

    override suspend fun markStale(accountId: Long, from: LocalDate) {
        val change = AssetStaleMark.PendingChange(
            date = clock.todayIn(TimeZone.currentSystemDefault()),
            id = UUID.randomUUID().toString()
        )
        update(accountId) { current -> AssetStaleMark.afterChange(current, from, change) }
    }

    override suspend fun pendingChangeId(accountId: Long): String? =
        dataStore.data.first().mark(accountId)?.pendingChange?.id

    override suspend fun onSnapshotRecorded(accountId: Long, date: LocalDate, changeId: String?) {
        // 首頁股價一變就會寫點，沒有記號時不用碰設定檔
        if (dataStore.data.first().mark(accountId) == null) return
        update(accountId) { current -> current?.afterRecorded(date, changeId) }
    }

    override suspend fun onRecompute(accountId: Long, clearedFrom: LocalDate, today: LocalDate) {
        update(accountId) { current -> current?.afterRecompute(clearedFrom, today) }
    }

    override suspend fun clearStale(accountId: Long) {
        update(accountId) { null }
    }

    /** 讀和寫在同一次 edit 裡，同時有別的改動也不會互相蓋掉 */
    private suspend fun update(accountId: Long, transform: (AssetStaleMark?) -> AssetStaleMark?) {
        dataStore.edit { prefs ->
            val mark = transform(prefs.mark(accountId))
            if (mark == null) prefs.remove(fromKey(accountId)) else prefs[fromKey(accountId)] = mark.from.toString()
            val change = mark?.pendingChange
            if (change == null) prefs.remove(changeKey(accountId)) else prefs[changeKey(accountId)] = "${change.date}/${change.id}"
        }
    }

    private fun Preferences.mark(accountId: Long): AssetStaleMark? {
        val from = this[fromKey(accountId)]?.toDateOrNull() ?: return null
        val change = this[changeKey(accountId)]?.let { stored ->
            stored.substringBefore('/').toDateOrNull()
                ?.let { AssetStaleMark.PendingChange(date = it, id = stored.substringAfter('/')) }
        }
        return AssetStaleMark(from, change)
    }

    private fun String.toDateOrNull(): LocalDate? = runCatching { LocalDate.parse(this) }.getOrNull()

    private fun fromKey(accountId: Long) = stringPreferencesKey("asset_history_stale_from_$accountId")

    private fun changeKey(accountId: Long) = stringPreferencesKey("asset_history_stale_change_$accountId")
}
