package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.HedgeThemeColor
import kotlinx.coroutines.flow.Flow

/** 避險頁的主題顏色選擇（只是顯示偏好，不進避險資料庫） */
interface HedgeThemePreferences {
    val themeFlow: Flow<HedgeThemeColor>

    suspend fun setTheme(theme: HedgeThemeColor)
}
