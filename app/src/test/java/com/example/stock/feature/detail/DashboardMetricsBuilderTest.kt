package com.example.stock.feature.detail

import com.example.stock.core.domain.model.DashboardIds
import com.example.stock.core.data.model.DashboardLayout
import com.example.stock.core.domain.model.DashboardSettingItem
import com.example.stock.feature.setting.DashboardPreviewSample
import org.junit.Assert.assertEquals
import org.junit.Test

/** 詳情頁看板與設定頁預覽共用的格子轉換 */
class DashboardMetricsBuilderTest {

    private val allOn = DashboardLayout.defaultItems.map { it.copy(isVisible = true) }

    private fun build(
        layout: List<DashboardSettingItem> = allOn,
        includeDividends: Boolean = true,
        isCumulative: Boolean = true
    ) = DashboardMetricsBuilder.build(
        layout = layout,
        position = DashboardPreviewSample.position,
        includeDividends = includeDividends,
        isCumulative = isCumulative,
        holdingDays = DashboardPreviewSample.HOLDING_DAYS
    )

    private fun valueOf(id: DashboardIds, isCumulative: Boolean = true) =
        build(isCumulative = isCumulative).first { it.id == id.key }

    @Test
    fun `只顯示開啟的項目且照版面順序`() {
        val layout = listOf(
            DashboardSettingItem(DashboardIds.SHARES, "持有股數", isVisible = true),
            DashboardSettingItem(DashboardIds.AVG_COST, "平均成本", isVisible = false),
            DashboardSettingItem(DashboardIds.HOLDING_DAYS, "持有天數", isVisible = true)
        )

        assertEquals(
            listOf(DashboardIds.SHARES.key, DashboardIds.HOLDING_DAYS.key),
            build(layout = layout).map { it.id }
        )
    }

    @Test
    fun `全部開啟時每個項目都有一格`() {
        assertEquals(11, build().size)
    }

    @Test
    fun `累積模式顯示淨投入、庫存模式顯示庫存成本`() {
        val cum = valueOf(DashboardIds.TOTAL_COST, isCumulative = true)
        val inv = valueOf(DashboardIds.TOTAL_COST, isCumulative = false)

        assertEquals("淨投入", cum.title)
        assertEquals("39,000", cum.value)
        assertEquals("庫存成本", inv.title)
        assertEquals("39,327", inv.value)
    }

    @Test
    fun `損益兩平價累積模式用公式、庫存模式用平均成本`() {
        assertEquals("37.50", valueOf(DashboardIds.BREAK_EVEN, isCumulative = true).value)
        assertEquals("39.33", valueOf(DashboardIds.BREAK_EVEN, isCumulative = false).value)
        assertEquals("損益兩平價", valueOf(DashboardIds.BREAK_EVEN).title)
    }

    @Test
    fun `平均成本和平均買價顯示兩位小數`() {
        assertEquals("39.33", valueOf(DashboardIds.AVG_COST).value)
        assertEquals("39.10", valueOf(DashboardIds.AVG_BUY).value)
    }

    @Test
    fun `持有天數顯示天數`() {
        val metric = valueOf(DashboardIds.HOLDING_DAYS)

        assertEquals("持有天數", metric.title)
        assertEquals("365 天", metric.value)
    }

    @Test
    fun `含息時已實現損益包含現金股息`() {
        // 範例：已實現 850 + 股息 1,500
        val withDiv = build(includeDividends = true).first { it.id == DashboardIds.REALIZED.key }
        val noDiv = build(includeDividends = false).first { it.id == DashboardIds.REALIZED.key }

        assertEquals("+2,350", withDiv.value)
        assertEquals("+850", noDiv.value)
    }

    @Test
    fun `累積模式含息時總損益等於未實現加已實現`() {
        val metrics = build(includeDividends = true, isCumulative = true)
        val total = metrics.first { it.id == DashboardIds.UNREALIZED.key }
        // 未實現 7,473 + 已實現 850 + 股息 1,500，股息只算一次
        assertEquals("+9,823", total.value)
    }
}
