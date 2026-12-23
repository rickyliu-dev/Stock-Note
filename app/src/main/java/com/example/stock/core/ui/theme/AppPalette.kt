package com.example.stock.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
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
 * 把色票套進 Material 配色（2026-12-23 補齊）。沒列在這裡的角色會留著 Material 3 預設的淺紫，
 * 所以彈出視窗、選單、日期選擇、預設卡片、框線和次要文字用到的都要設。
 *
 * [ColorScheme.secondary] 當「選中的強調色」用（底部分頁、首頁和統計的分頁、選單打勾、首頁的 +）：
 * 有色票的主題就是主色，紫（原本）沿用 Theme.kt 的紅色。
 * error 不動：刪除、警示維持紅色。
 */
fun ColorScheme.withPalette(palette: AppPalette): ColorScheme {
    // 灰字與框線：中性灰帶一點主題色
    val mutedText = lerp(palette.dark, Color(0xFF5A5A5A), 0.6f)
    return copy(
        primary = palette.primary,
        onPrimary = Color.White,
        primaryContainer = palette.soft,
        onPrimaryContainer = palette.dark,
        inversePrimary = palette.soft,
        secondary = palette.primary,
        onSecondary = Color.White,
        secondaryContainer = palette.soft,
        onSecondaryContainer = palette.dark,
        tertiary = palette.dark,
        onTertiary = Color.White,
        tertiaryContainer = palette.soft,
        onTertiaryContainer = palette.dark,
        background = palette.background,
        surface = palette.background,
        surfaceVariant = palette.soft,
        onSurfaceVariant = mutedText,
        surfaceTint = palette.primary,
        inverseSurface = palette.dark,
        inverseOnSurface = Color.White,
        outline = lerp(mutedText, Color.White, 0.3f),
        outlineVariant = lerp(palette.soft, mutedText, 0.15f),
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color.White,
        // 選單 → 彈出視窗、日期選擇 → 預設卡片，一階比一階深
        surfaceContainer = lerp(palette.background, palette.soft, 0.4f),
        surfaceContainerHigh = lerp(palette.background, palette.soft, 0.6f),
        surfaceContainerHighest = palette.soft
    )
}

/** 目前主題的色票；null＝紫（原本），畫面用原來的配色 */
val LocalAppPalette = staticCompositionLocalOf<AppPalette?> { null }

/**
 * 畫面上自己寫死、不在配色表裡的底色與線條：有色票的主題用 [themed]，紫（原本）維持 [original]。
 * 賺賠、刪除、狀態警示的顏色不要用這個，那些不跟主題。
 */
@Composable
@ReadOnlyComposable
fun themedColor(original: Color, themed: Color): Color =
    if (LocalAppPalette.current == null) original else themed

/**
 * 整個 App 外面包一層：照選的主題換主色與底色（MainActivity 用）。
 * 狀態色（賺賠紅綠、維持率綠、比例橘、缺口紅）是寫死的顏色或 error，不會跟著換。
 * 四種主題都走同一個 MaterialTheme，換主題時畫面狀態不會被重建。
 */
@Composable
fun AppThemed(theme: AppThemeColor, content: @Composable () -> Unit) {
    val palette = theme.palette()
    val base = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalAppPalette provides palette) {
        MaterialTheme(
            colorScheme = if (palette == null) base else base.withPalette(palette),
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
            content = content
        )
    }
}
