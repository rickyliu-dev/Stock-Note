package com.example.stock.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    featureEntries: Set<@JvmSuppressWildcards FeatureEntry>,
    settingsEntries: Set<@JvmSuppressWildcards SettingsEntry>,
    accountPrompts: Set<@JvmSuppressWildcards AccountPrompt>,
    navOrderRepository: NavOrderRepository
) : ViewModel() {
    private val _selectedTabIndex = MutableStateFlow(0)
    val selectedTabIndex = _selectedTabIndex.asStateFlow()

    // flavor 提供的功能入口；注入後不會再變，依標題排序讓註冊順序固定
    val featureEntries: List<FeatureEntry> = featureEntries.sortedBy { it.title }

    // 只用來在 MainNavGraph 註冊路由；設定頁的顯示由 SettingsViewModel 提供
    val settingsEntries: List<SettingsEntry> = settingsEntries.sortedBy { it.title }

    // 首頁進入帳戶時的插入點（卡 41），basic 為空
    val accountPrompts: List<AccountPrompt> = accountPrompts.toList()

    private val defaultPages = NavPage.defaults(featureEntries)

    /**
     * 底部分頁列（2026-12-18 起照「設定 → 底部導覽列」的順序）。
     * null = 還在讀存的順序，先不畫分頁列，免得一打開閃一下預設順序。
     */
    val bottomBar: StateFlow<BottomBarLayout.Split<NavPage>?> = navOrderRepository.savedKeys
        .map { keys -> BottomBarLayout.split(BottomBarLayout.applyOrder(defaultPages, keys) { it.key }) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun selectTab(index: Int) {
        _selectedTabIndex.value = index
    }
}
