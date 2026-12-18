package com.example.stock.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.stock.core.domain.model.AppThemeColor
import com.example.stock.core.domain.repository.AppThemeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** 存在核心的 user_settings DataStore，不動資料庫 */
@Singleton
class AppThemeRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : AppThemeRepository {

    override val themeFlow: Flow<AppThemeColor> = dataStore.data
        .map { AppThemeColor.fromKey(it[THEME]) }
        .distinctUntilChanged()

    override suspend fun setTheme(theme: AppThemeColor) {
        dataStore.edit { it[THEME] = theme.name }
    }

    private companion object {
        // 沿用原本避險設定存的 key（同一個 DataStore），更新後原本選的顏色直接沿用，不用搬資料
        val THEME = stringPreferencesKey("hedge_theme_color")
    }
}
