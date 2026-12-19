package com.example.stock.core.domain.widget

import com.example.stock.core.domain.hedge.model.MaintenanceStatus
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class AssetWidgetTextTest {

    @Test
    fun money_usesWanAboveTenThousand() {
        assertEquals("182.3 萬", AssetWidgetText.money(1_823_456L))
        assertEquals("1,000.0 萬", AssetWidgetText.money(10_000_000L))
        assertEquals("1.0 萬", AssetWidgetText.money(10_000L))
        assertEquals("-80.0 萬", AssetWidgetText.money(-800_000L))
    }

    @Test
    fun money_smallNumbersStayInYuan() {
        assertEquals("9,500", AssetWidgetText.money(9_500L))
        assertEquals("0", AssetWidgetText.money(0L))
        assertEquals("-9,999", AssetWidgetText.money(-9_999L))
    }

    @Test
    fun ratio_oneDecimal_orUnknown() {
        assertEquals("316.7%", AssetWidgetText.ratio(BigDecimal("316.666")))
        assertEquals("算不出來", AssetWidgetText.ratio(null))
    }

    @Test
    fun statusLabel() {
        assertEquals("低於下限", AssetWidgetText.statusLabel(MaintenanceStatus.MUST_TOP_UP))
        assertEquals("低於基準", AssetWidgetText.statusLabel(MaintenanceStatus.BELOW_BASE))
        assertEquals("", AssetWidgetText.statusLabel(MaintenanceStatus.OK))
        assertEquals("", AssetWidgetText.statusLabel(null))
    }
}
