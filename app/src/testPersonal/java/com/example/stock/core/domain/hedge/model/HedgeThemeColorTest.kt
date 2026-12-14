package com.example.stock.core.domain.hedge.model

import org.junit.Assert.assertEquals
import org.junit.Test

/** 避險頁改版：主題顏色存成字串，讀回來要對得上；沒存過或認不得時用預設墨綠 */
class HedgeThemeColorTest {

    @Test
    fun `存過的主題 讀回同一個`() {
        HedgeThemeColor.entries.forEach { theme ->
            assertEquals(theme, HedgeThemeColor.fromKey(theme.name))
        }
    }

    @Test
    fun `沒存過 用預設墨綠`() {
        assertEquals(HedgeThemeColor.GREEN, HedgeThemeColor.fromKey(null))
        assertEquals(HedgeThemeColor.GREEN, HedgeThemeColor.DEFAULT)
    }

    @Test
    fun `認不得的字串 用預設`() {
        assertEquals(HedgeThemeColor.DEFAULT, HedgeThemeColor.fromKey("ORANGE"))
    }
}
