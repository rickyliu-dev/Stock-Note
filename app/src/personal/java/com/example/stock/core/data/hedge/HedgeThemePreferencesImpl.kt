package com.example.stock.core.data.hedge

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.stock.core.domain.hedge.model.HedgeThemeColor
import com.example.stock.core.domain.hedge.repository.HedgeThemePreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** 存在核心的 user_settings DataStore（和期貨部位的彙總／明細一樣，不升避險資料庫版本） */
@Singleton
class HedgeThemePreferencesImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>
) : HedgeThemePreferences {

    override val themeFlow: Flow<HedgeThemeColor> = dataStore.data.map { HedgeThemeColor.fromKey(it[THEME]) }

    override suspend fun setTheme(theme: HedgeThemeColor) {
        dataStore.edit { it[THEME] = theme.name }
    }

    private companion object {
        val THEME = stringPreferencesKey("hedge_theme_color")
    }
}
