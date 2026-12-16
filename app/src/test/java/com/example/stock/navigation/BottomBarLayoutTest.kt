package com.example.stock.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BottomBarLayoutTest {

    @Test
    fun basic_noFeatures_noMore() {
        val split = BottomBarLayout.split(emptyList<String>())
        assertEquals(emptyList<String>(), split.onBar)
        assertFalse(split.hasMore)
    }

    @Test
    fun personal_twoFeatures_fitWithoutMore() {
        val split = BottomBarLayout.split(listOf("波段", "避險"))
        assertEquals(listOf("波段", "避險"), split.onBar)
        assertFalse(split.hasMore)
    }

    @Test
    fun threeFeatures_lastSlotBecomesMore() {
        val split = BottomBarLayout.split(listOf("波段", "避險", "新功能"))
        assertEquals(listOf("波段"), split.onBar)
        assertEquals(listOf("避險", "新功能"), split.inMore)
        assertTrue(split.hasMore)
    }
}
