package com.example.stock.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** 主題顏色（整個 App 共用）：主題顏色存成字串，讀回來要對得上；沒存過或認不得時用預設墨綠 */
class AppThemeColorTest {

    @Test
    fun `存過的主題 讀回同一個`() {
        AppThemeColor.entries.forEach { theme ->
            assertEquals(theme, AppThemeColor.fromKey(theme.name))
        }
    }

    @Test
    fun `沒存過 用預設墨綠`() {
        assertEquals(AppThemeColor.GREEN, AppThemeColor.fromKey(null))
        assertEquals(AppThemeColor.GREEN, AppThemeColor.DEFAULT)
    }

    @Test
    fun `認不得的字串 用預設`() {
        assertEquals(AppThemeColor.DEFAULT, AppThemeColor.fromKey("ORANGE"))
    }

    @Test
    fun `原本避險設定存的值 換到主設定後照樣讀得到`() {
        // 主設定沿用同一個存檔 key，原本在避險選的值（列舉名稱）要原樣對回去
        listOf("GREEN", "GRAPHITE", "NAVY", "PURPLE").forEach { saved ->
            assertEquals(saved, AppThemeColor.fromKey(saved).name)
        }
    }
}
