package com.example.stock.core.domain.hedge.calc

import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 表格照年、月換頁（2026-12-23）：可花／買回紀錄和選擇權已平倉共用。 */
class HedgeMonthPagingTest {

    private val months = listOf("202702", "202612", "202609", "202511")

    @Test
    fun `日期換成月份補零`() {
        assertEquals("202702", HedgeMonthPaging.monthOf(LocalDate(2027, 2, 3)))
    }

    @Test
    fun `沒選月份時顯示最新的月份 沒有紀錄是 null`() {
        assertEquals("202702", HedgeMonthPaging.currentMonth(months, null))
        assertNull(HedgeMonthPaging.currentMonth(emptyList(), null))
        assertNull(HedgeMonthPaging.currentMonth(emptyList(), "202612"))
    }

    @Test
    fun `選的月份紀錄刪光時改用較早的月份 沒有更早的就用較晚的`() {
        assertEquals("202612", HedgeMonthPaging.currentMonth(months, "202612"))
        assertEquals("202609", HedgeMonthPaging.currentMonth(months, "202610"))
        assertEquals("202511", HedgeMonthPaging.currentMonth(months, "202501"))
    }

    @Test
    fun `明細一頁一個月 換頁跳過沒有紀錄的月份`() {
        assertEquals(
            HedgeMonthPage(months = listOf("202612"), earlier = "202609", later = "202702"),
            HedgeMonthPaging.page(months, "202612", byYear = false)
        )
        assertNull(HedgeMonthPaging.page(months, "202702", byYear = false).later)
        assertNull(HedgeMonthPaging.page(months, "202511", byYear = false).earlier)
    }

    @Test
    fun `彙總一頁一年 換年停在那一年最新的月份`() {
        assertEquals(
            HedgeMonthPage(months = listOf("202612", "202609"), earlier = "202511", later = "202702"),
            HedgeMonthPaging.page(months, "202609", byYear = true)
        )
        assertEquals("202612", HedgeMonthPaging.page(months, "202511", byYear = true).later)
        assertNull(HedgeMonthPaging.page(months, "202702", byYear = true).later)
        assertNull(HedgeMonthPaging.page(months, "202511", byYear = true).earlier)
    }

    @Test
    fun `只有一頁時兩邊都不能換`() {
        assertTrue(HedgeMonthPaging.page(listOf("202612", "202611"), "202612", byYear = true).isOnlyPage)
        assertFalse(HedgeMonthPaging.page(listOf("202612", "202611"), "202612", byYear = false).isOnlyPage)
    }
}
