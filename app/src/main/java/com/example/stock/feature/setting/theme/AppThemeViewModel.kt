package com.example.stock.feature.setting.theme

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.model.AppThemeColor
import com.example.stock.core.domain.repository.AppThemeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** 讀寫整個 App 的主題顏色；MainActivity 和設定頁各拿一份，讀的是同一個 DataStore，一改兩邊都會更新 */
@HiltViewModel
class AppThemeViewModel @Inject constructor(
    private val repository: AppThemeRepository
) : ViewModel() {

    /** null = 還在讀取 */
    val theme: StateFlow<AppThemeColor?> = repository.themeFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setTheme(theme: AppThemeColor) {
        viewModelScope.launch { repository.setTheme(theme) }
    }
}
