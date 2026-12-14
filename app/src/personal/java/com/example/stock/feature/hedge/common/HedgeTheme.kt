package com.example.stock.feature.hedge.common

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.example.stock.core.domain.hedge.model.HedgeThemeColor
import com.example.stock.core.domain.hedge.repository.HedgeThemePreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * 一組主題顏色（避險頁改版設計稿的色票）。
 *
 * @param primary 主色：按鈕、選中的分頁
 * @param dark 深一階：未選中分頁的字、強調字
 * @param soft 淺色：區塊底色、分頁切換的底
 * @param background 頁面底色
 */
data class HedgePalette(
    val primary: Color,
    val dark: Color,
    val soft: Color,
    val background: Color
)

/** 主題 → 色票；PURPLE（原本）回傳 null，代表不覆蓋 App 原本的配色 */
fun HedgeThemeColor.palette(): HedgePalette? = when (this) {
    HedgeThemeColor.GREEN -> HedgePalette(Color(0xFF2F6B4F), Color(0xFF1F4D38), Color(0xFFE3EFE8), Color(0xFFF7FAF8))
    HedgeThemeColor.GRAPHITE -> HedgePalette(Color(0xFF37474F), Color(0xFF263238), Color(0xFFECEFF1), Color(0xFFFAFAFA))
    HedgeThemeColor.NAVY -> HedgePalette(Color(0xFF2B5C8A), Color(0xFF1D4266), Color(0xFFE2ECF5), Color(0xFFF6F9FC))
    HedgeThemeColor.PURPLE -> null
}

/** 設定頁色點用的代表色（紫用原本 App 的主色調） */
fun HedgeThemeColor.swatch(): Color = palette()?.primary ?: Color(0xFF5B4B9E)

/** 讀寫避險頁的主題顏色；掛在避險那組路由（GRAPH）上，整組畫面共用一份 */
@HiltViewModel
class HedgeThemeViewModel @Inject constructor(
    private val preferences: HedgeThemePreferences
) : ViewModel() {

    /** null = 還在讀取 */
    val theme: StateFlow<HedgeThemeColor?> = preferences.themeFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setTheme(theme: HedgeThemeColor) {
        viewModelScope.launch { preferences.setTheme(theme) }
    }
}

/**
 * 避險畫面外面包一層：照選的主題換主色與底色。只換避險這組畫面，App 其他頁不受影響。
 * 狀態色（維持率綠、比例橘、缺口紅）是寫死的顏色或 error，不會跟著換。
 *
 * @param owner 主題 ViewModel 掛在哪裡；傳避險 GRAPH 的 back stack entry，整組共用一份
 */
@Composable
fun HedgeThemed(owner: ViewModelStoreOwner, content: @Composable () -> Unit) {
    val viewModel: HedgeThemeViewModel = hiltViewModel(owner)
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    // 第一次讀取前不畫，避免先閃一下預設色
    val current = theme ?: return
    val palette = current.palette()
    val base = MaterialTheme.colorScheme
    // 紫（原本）不覆蓋配色；四種主題都走同一個 MaterialTheme，換主題時畫面狀態不會被重建
    val colors = if (palette == null) base else base.copy(
        primary = palette.primary,
        onPrimary = Color.White,
        primaryContainer = palette.soft,
        onPrimaryContainer = palette.dark,
        secondaryContainer = palette.soft,
        onSecondaryContainer = palette.dark,
        surfaceVariant = palette.soft,
        background = palette.background,
        surface = palette.background,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color.White
    )
    MaterialTheme(
        colorScheme = colors,
        typography = MaterialTheme.typography,
        shapes = MaterialTheme.shapes,
        content = content
    )
}
