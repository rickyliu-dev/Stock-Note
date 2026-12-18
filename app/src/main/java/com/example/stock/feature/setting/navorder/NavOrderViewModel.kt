package com.example.stock.feature.setting.navorder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.stock.navigation.BottomBarLayout
import com.example.stock.navigation.FeatureEntry
import com.example.stock.navigation.NavOrderRepository
import com.example.stock.navigation.NavPage
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 底部導覽列順序（2026-12-18）：所有頁面排成一列，按上移／下移馬上存。
 * Basic 只列 Basic 有的頁面（持股、統計、設定），flavor 的功能由 Set<FeatureEntry> 提供。
 */
@HiltViewModel
class NavOrderViewModel @Inject constructor(
    featureEntries: Set<@JvmSuppressWildcards FeatureEntry>,
    private val repository: NavOrderRepository
) : ViewModel() {

    private val defaultPages = NavPage.defaults(featureEntries)

    /** null = 還在讀 */
    val pages: StateFlow<List<NavPage>?> = repository.savedKeys
        .map { keys -> BottomBarLayout.applyOrder(defaultPages, keys) { it.key } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    /** 超過這個數量才有「更多」 */
    val maxItems: Int = BottomBarLayout.MAX_ITEMS

    fun move(from: Int, to: Int) {
        val current = pages.value ?: return
        val moved = BottomBarLayout.move(current, from, to)
        if (moved === current) return
        viewModelScope.launch { repository.save(moved.map { it.key }) }
    }

    fun resetToDefault() {
        viewModelScope.launch { repository.reset() }
    }
}
