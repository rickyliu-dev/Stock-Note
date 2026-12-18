package com.example.stock.core.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.stock.core.domain.model.AppThemeColor

/**
 * 一組主題顏色（避險頁改版設計稿的色票，2026-12-18 起整個 App 共用）。
 *
 * @param primary 主色：按鈕、選中的分頁
 * @param dark 深一階：未選中分頁的字、強調字
 * @param soft 淺色：區塊底色、分頁切換的底
 * @param background 頁面底色
 */
data class AppPalette(
    val primary: Color,
    val dark: Color,
    val soft: Color,
    val background: Color
)

/** 主題 → 色票；PURPLE（原本）回傳 null，代表不覆蓋 App 原本的配色 */
fun AppThemeColor.palette(): AppPalette? = when (this) {
    AppThemeColor.GREEN -> AppPalette(Color(0xFF2F6B4F), Color(0xFF1F4D38), Color(0xFFE3EFE8), Color(0xFFF7FAF8))
    AppThemeColor.GRAPHITE -> AppPalette(Color(0xFF37474F), Color(0xFF263238), Color(0xFFECEFF1), Color(0xFFFAFAFA))
    AppThemeColor.NAVY -> AppPalette(Color(0xFF2B5C8A), Color(0xFF1D4266), Color(0xFFE2ECF5), Color(0xFFF6F9FC))
    AppThemeColor.PURPLE -> null
}

/** 設定頁色點用的代表色（紫用原本 App 的主色調） */
fun AppThemeColor.swatch(): Color = palette()?.primary ?: Color(0xFF5B4B9E)

/**
 * 整個 App 外面包一層：照選的主題換主色與底色（MainActivity 用）。
 * 狀態色（賺賠紅綠、維持率綠、比例橘、缺口紅）是寫死的顏色或 error，不會跟著換。
 * 四種主題都走同一個 MaterialTheme，換主題時畫面狀態不會被重建。
 */
@Composable
fun AppThemed(theme: AppThemeColor, content: @Composable () -> Unit) {
    val palette = theme.palette()
    val base = MaterialTheme.colorScheme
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
