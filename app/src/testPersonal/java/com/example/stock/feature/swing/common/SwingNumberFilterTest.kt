package com.example.stock.feature.swing.common

import org.junit.Assert.assertEquals
import org.junit.Test

/** 季結算數字欄位只留下數字（雜項 28） */
class SwingNumberFilterTest {

    @Test
    fun `整數欄位只留數字`() {
        assertEquals("7852", SwingNumberFilter.filter("7,852 元", signed = false, decimal = false))
        assertEquals("12", SwingNumberFilter.filter("-1.2", signed = false, decimal = false))
    }

    @Test
    fun `可負數欄位只認開頭的負號 全形負號也算`() {
        assertEquals("-177090", SwingNumberFilter.filter("-177,090", signed = true, decimal = false))
        assertEquals("-5", SwingNumberFilter.filter("－5", signed = true, decimal = false))
        assertEquals("53", SwingNumberFilter.filter("5-3", signed = true, decimal = false))
    }

    @Test
    fun `小數欄位只留一個小數點`() {
        assertEquals("112.4", SwingNumberFilter.filter("112.4", signed = false, decimal = true))
        assertEquals("1.23", SwingNumberFilter.filter("1.2.3", signed = false, decimal = true))
        assertEquals("", SwingNumberFilter.filter("abc", signed = true, decimal = true))
    }
}
