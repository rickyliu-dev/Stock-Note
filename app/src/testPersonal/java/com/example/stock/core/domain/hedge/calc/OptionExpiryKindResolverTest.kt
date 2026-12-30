package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionExpiryKind.FRIDAY
import com.example.stock.core.domain.hedge.model.OptionExpiryKind.MONTHLY
import com.example.stock.core.domain.hedge.model.OptionExpiryKind.WEDNESDAY
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 從結算日看是週三選、週五選還是月選 */
class OptionExpiryKindResolverTest {

    @Test
    fun `一月的每個週三 只有第三個是月選`() {
        val kinds = listOf(6, 13, 20, 27).map { OptionExpiryKindResolver.resolve(LocalDate(2027, 1, it)) }
        assertEquals(listOf(WEDNESDAY, WEDNESDAY, MONTHLY, WEDNESDAY), kinds)
    }

    @Test
    fun `一號就是週三 和 二號才是週三 的月份`() {
        // 2027/9/1 是週三，第三個是 15 號；2027/2 第一個週三是 3 號，第三個是 17 號
        assertEquals(MONTHLY, OptionExpiryKindResolver.resolve(LocalDate(2027, 9, 15)))
        assertEquals(WEDNESDAY, OptionExpiryKindResolver.resolve(LocalDate(2027, 9, 22)))
        assertEquals(MONTHLY, OptionExpiryKindResolver.resolve(LocalDate(2027, 2, 17)))
    }

    @Test
    fun `週五是週五選 第三週的週五也是`() {
        assertEquals(FRIDAY, OptionExpiryKindResolver.resolve(LocalDate(2027, 1, 8)))
        assertEquals(FRIDAY, OptionExpiryKindResolver.resolve(LocalDate(2027, 1, 22)))
    }

    @Test
    fun `放假順延到週一 看不出來 要自己選`() {
        assertNull(OptionExpiryKindResolver.resolve(LocalDate(2027, 1, 4)))
        assertNull(OptionExpiryKindResolver.resolve(LocalDate(2027, 1, 7)))
    }
}
