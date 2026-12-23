package com.example.stock.core.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.stock.core.domain.model.AppThemeColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 主題色票套進 Material 配色（2026-12-23）：不留預設的淺紫、字看得清楚、紅色警示不變 */
class AppPaletteTest {

    private val base = lightColorScheme()
    private val themed: Map<AppThemeColor, ColorScheme> = AppThemeColor.entries
        .mapNotNull { theme -> theme.palette()?.let { theme to base.withPalette(it) } }
        .toMap()

    private fun contrast(a: Color, b: Color): Float {
        val light = maxOf(a.luminance(), b.luminance())
        val dark = minOf(a.luminance(), b.luminance())
        return (light + 0.05f) / (dark + 0.05f)
    }

    @Test
    fun `紫（原本）不套色票，其他三個都套`() {
        assertNull(AppThemeColor.PURPLE.palette())
        assertEquals(setOf(AppThemeColor.GREEN, AppThemeColor.GRAPHITE, AppThemeColor.NAVY), themed.keys)
    }

    @Test
    fun `彈出視窗、選單、卡片、框線和強調色不留 Material 預設的紫`() {
        val roles: List<(ColorScheme) -> Color> = listOf(
            { it.primary }, { it.secondary }, { it.tertiary },
            { it.surfaceVariant }, { it.onSurfaceVariant }, { it.surfaceTint },
            { it.outline }, { it.outlineVariant }, { it.inversePrimary }, { it.inverseSurface },
            { it.surfaceContainer }, { it.surfaceContainerHigh }, { it.surfaceContainerHighest }
        )
        themed.forEach { (theme, scheme) ->
            roles.forEachIndexed { index, role -> assertNotEquals("$theme 第 $index 個", role(base), role(scheme)) }
        }
    }

    @Test
    fun `選中的強調色就是主題的主色`() {
        themed.forEach { (theme, scheme) -> assertEquals(theme.palette()!!.primary, scheme.secondary) }
    }

    @Test
    fun `字和底色的對比夠`() {
        themed.forEach { (theme, scheme) ->
            listOf(scheme.background, scheme.surfaceContainer, scheme.surfaceContainerHigh, scheme.surfaceContainerHighest)
                .forEach { container ->
                    assertTrue("$theme 灰字", contrast(scheme.onSurfaceVariant, container) >= 4.5f)
                    assertTrue("$theme 主色字", contrast(scheme.primary, container) >= 4.5f)
                    assertTrue("$theme 框線", contrast(scheme.outline, container) >= 3f)
                }
            assertTrue("$theme + 按鈕", contrast(scheme.onSecondary, scheme.secondary) >= 4.5f)
            assertTrue("$theme 訊息列按鈕", contrast(scheme.inversePrimary, scheme.inverseSurface) >= 4.5f)
        }
    }

    @Test
    fun `刪除和警示的紅色不跟主題`() {
        themed.values.forEach { scheme ->
            assertEquals(base.error, scheme.error)
            assertEquals(base.errorContainer, scheme.errorContainer)
        }
    }
}
