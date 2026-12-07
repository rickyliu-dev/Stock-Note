package com.example.stock.feature.home.component

import com.example.stock.core.domain.asset.AssetChartMode
import com.example.stock.core.domain.asset.AssetHistoryPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 雜項 17：走勢圖點選後的標籤 */
class AssetChartSelectionTextTest {

    private val point = AssetHistoryPoint(date = "2026-12-05", totalAssets = 1_074_991.0, investedCapital = 917_239.0)

    @Test
    fun `總資產模式顯示日期與總資產 有投入時加投入與損益`() {
        assertEquals("2026-12-05　總資產 1,074,991", AssetChartSelectionText.title(point, AssetChartMode.TOTAL_ASSETS, 1_074_991.0))
        assertEquals("投入 917,239　損益 +157,752", AssetChartSelectionText.detail(point, AssetChartMode.TOTAL_ASSETS))
    }

    @Test
    fun `累積損益模式顯示有正負號的損益 不顯示投入`() {
        assertEquals("2026-12-05　累積損益 -1,200", AssetChartSelectionText.title(point, AssetChartMode.CUMULATIVE_PROFIT, -1_200.0))
        assertNull(AssetChartSelectionText.detail(point, AssetChartMode.CUMULATIVE_PROFIT))
    }

    @Test
    fun `沒有投入本金的舊資料不顯示投入與損益`() {
        val old = point.copy(investedCapital = null)

        assertNull(AssetChartSelectionText.detail(old, AssetChartMode.TOTAL_ASSETS))
    }
}
