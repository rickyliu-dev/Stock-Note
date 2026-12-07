package com.example.stock.core.data.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import com.example.stock.core.domain.model.DashboardIds
import com.example.stock.core.domain.model.DashboardSettingItem

class DashboardLayoutTest {

    /** 改版前存在 DataStore 的版面 JSON：九格、使用者把已實現損益移到最前面並關掉股息收入 */
    private val oldSavedJson = """
        [
          {"id":"REALIZED","title":"已實現損益","isVisible":true},
          {"id":"AVG_COST","title":"平均成本","isVisible":true},
          {"id":"AVG_BUY","title":"平均買價","isVisible":true},
          {"id":"SHARES","title":"持有股數","isVisible":true},
          {"id":"MARKET_VAL","title":"總市值","isVisible":true},
          {"id":"TOTAL_COST","title":"總成本","isVisible":true},
          {"id":"DIVIDEND","title":"股息收入","isVisible":false},
          {"id":"DAILY_PROFIT","title":"今日損益","isVisible":true},
          {"id":"UNREALIZED","title":"未實現損益","isVisible":true}
        ]
    """.trimIndent()

    @Test
    fun `沒存過版面時用預設版面且原本九格開啟、新項目關閉`() {
        val layout = DashboardLayout.normalize(null)

        assertEquals(DashboardLayout.defaultItems, layout)
        assertEquals(9, layout.count { it.isVisible })
        assertFalse(layout.first { it.id == DashboardIds.BREAK_EVEN }.isVisible)
        assertFalse(layout.first { it.id == DashboardIds.HOLDING_DAYS }.isVisible)
    }

    @Test
    fun `舊版面保留順序與開關並在最後補上新項目`() {
        val saved = Json.decodeFromString<List<DashboardSettingItem>>(oldSavedJson)

        val layout = DashboardLayout.normalize(saved)

        assertEquals(
            listOf(
                DashboardIds.REALIZED, DashboardIds.AVG_COST, DashboardIds.AVG_BUY, DashboardIds.SHARES,
                DashboardIds.MARKET_VAL, DashboardIds.TOTAL_COST, DashboardIds.DIVIDEND,
                DashboardIds.DAILY_PROFIT, DashboardIds.UNREALIZED,
                DashboardIds.BREAK_EVEN, DashboardIds.HOLDING_DAYS
            ),
            layout.map { it.id }
        )
        assertFalse(layout.first { it.id == DashboardIds.DIVIDEND }.isVisible)
        assertFalse(layout.first { it.id == DashboardIds.BREAK_EVEN }.isVisible)
        assertFalse(layout.first { it.id == DashboardIds.HOLDING_DAYS }.isVisible)
    }

    @Test
    fun `名稱改用目前版本而不是存起來的舊字串`() {
        val saved = Json.decodeFromString<List<DashboardSettingItem>>(oldSavedJson)

        val layout = DashboardLayout.normalize(saved)

        assertEquals("淨投入／庫存成本", layout.first { it.id == DashboardIds.TOTAL_COST }.title)
        assertTrue(layout.all { it.title == DashboardLayout.titleOf(it.id) })
    }

    @Test
    fun `去掉重複項目與看板不提供的項目`() {
        val saved = listOf(
            DashboardSettingItem(DashboardIds.SHARES, "持有股數", isVisible = false),
            DashboardSettingItem(DashboardIds.SHARES, "持有股數", isVisible = true),
            DashboardSettingItem(DashboardIds.CUMULATIVE_PROFIT, "累積損益")
        )

        val layout = DashboardLayout.normalize(saved)

        assertEquals(1, layout.count { it.id == DashboardIds.SHARES })
        assertFalse(layout.first().isVisible) // 重複時保留第一筆
        assertFalse(layout.any { it.id == DashboardIds.CUMULATIVE_PROFIT })
        assertEquals(DashboardLayout.defaultItems.size, layout.size)
    }

    @Test
    fun `所有項目都可以同時開啟`() {
        val allOn = DashboardLayout.defaultItems.map { it.copy(isVisible = true) }

        val layout = DashboardLayout.normalize(allOn)

        assertTrue(layout.all { it.isVisible })
        assertEquals(11, layout.size)
    }
}
