package com.example.stock.core.domain.repository

import com.example.stock.core.domain.model.AppThemeColor
import kotlinx.coroutines.flow.Flow

/** 整個 App 的主題顏色選擇（只是顯示偏好，不進資料庫） */
interface AppThemeRepository {
    val themeFlow: Flow<AppThemeColor>

    suspend fun setTheme(theme: AppThemeColor)
}
