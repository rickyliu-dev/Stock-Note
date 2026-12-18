package com.example.stock.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomBarLayoutTest {

    private val personalDefault = listOf("持股", "統計", "波段", "避險", "資產", "設定")

    @Test
    fun basic_threePages_allOnBar() {
        val split = BottomBarLayout.split(listOf("持股", "統計", "設定"))
        assertEquals(listOf("持股", "統計", "設定"), split.onBar)
        assertFalse(split.hasMore)
    }

    @Test
    fun fivePages_fitWithoutMore() {
        val split = BottomBarLayout.split(listOf("持股", "統計", "波段", "避險", "設定"))
        assertEquals(5, split.onBar.size)
        assertFalse(split.hasMore)
    }

    @Test
    fun sixPages_firstFourOnBar_restInMoreInOrder() {
        val split = BottomBarLayout.split(personalDefault)
        assertEquals(listOf("持股", "統計", "波段", "避險"), split.onBar)
        assertEquals(listOf("資產", "設定"), split.inMore)
        assertTrue(split.hasMore)
    }

    @Test
    fun applyOrder_nothingSaved_keepsDefault() {
        assertEquals(personalDefault, BottomBarLayout.applyOrder(personalDefault, emptyList()) { it })
    }

    @Test
    fun applyOrder_savedFirst_thenNewPagesInDefaultOrder() {
        // 存的時候還沒有「資產」：照存的排，新頁面接在後面
        val saved = listOf("避險", "持股", "設定", "統計", "波段")
        assertEquals(
            listOf("避險", "持股", "設定", "統計", "波段", "資產"),
            BottomBarLayout.applyOrder(personalDefault, saved) { it }
        )
    }

    @Test
    fun applyOrder_skipsUnknownAndDuplicateKeys() {
        // Basic 讀到 personal 存的順序：沒有的頁面略過
        val basic = listOf("持股", "統計", "設定")
        val saved = listOf("避險", "設定", "設定", "持股", "資產")
        assertEquals(listOf("設定", "持股", "統計"), BottomBarLayout.applyOrder(basic, saved) { it })
    }

    @Test
    fun move_upAndDown() {
        assertEquals(
            listOf("持股", "統計", "資產", "波段", "避險", "設定"),
            BottomBarLayout.move(personalDefault, from = 4, to = 2)
        )
        assertEquals(
            listOf("統計", "持股", "波段", "避險", "資產", "設定"),
            BottomBarLayout.move(personalDefault, from = 0, to = 1)
        )
    }

    @Test
    fun move_outOfRange_returnsSameList() {
        assertSame(personalDefault, BottomBarLayout.move(personalDefault, from = 0, to = -1))
        assertSame(personalDefault, BottomBarLayout.move(personalDefault, from = 5, to = 6))
    }
}
