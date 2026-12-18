package com.example.stock.core.data.navigation

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.stock.navigation.NavOrderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** 底部導覽列順序存在核心的 user_settings DataStore（不動資料庫），代號用逗號隔開 */
@Singleton
class NavOrderRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : NavOrderRepository {

    override val savedKeys: Flow<List<String>> = dataStore.data
        .map { prefs -> prefs[ORDER]?.split(SEPARATOR)?.filter { it.isNotBlank() }.orEmpty() }
        .distinctUntilChanged()

    override suspend fun save(keys: List<String>) {
        dataStore.edit { it[ORDER] = keys.joinToString(SEPARATOR) }
    }

    override suspend fun reset() {
        dataStore.edit { it.remove(ORDER) }
    }

    private companion object {
        val ORDER = stringPreferencesKey("bottom_nav_order")
        const val SEPARATOR = ","
    }
}
