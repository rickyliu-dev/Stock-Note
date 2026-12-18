package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.model.AssetSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 多帳戶走勢（2026-12-18）：各帳戶首頁的資產走勢一天一天加起來 */
class MultiAccountTrendCalculatorTest {

    private fun snap(account: Long, date: String, total: Double, invested: Double? = total) =
        AssetSnapshot(accountId = account, date = date, totalAssets = total, cashBalance = 0.0, investedCapital = invested)

    @Test
    fun `同一天加起來，日期取聯集`() {
        val a = listOf(snap(1, "2026-12-01", 100.0), snap(1, "2026-12-02", 110.0))
        val b = listOf(snap(2, "2026-12-02", 50.0), snap(2, "2026-12-03", 60.0))
        val combined = MultiAccountTrendCalculator.combine(listOf(a, b))

        assertEquals(listOf("2026-12-01", "2026-12-02", "2026-12-03"), combined.map { it.date })
        // 12/01：B 還沒開始算 0；12/03：A 沒紀錄用前一天的 110
        assertEquals(listOf(100.0, 160.0, 170.0), combined.map { it.totalAssets })
    }

    @Test
    fun `投入本金也加起來，任一帳戶沒有本金資料時是 null`() {
        val a = listOf(snap(1, "2026-12-01", 100.0, invested = 90.0), snap(1, "2026-12-02", 110.0, invested = 90.0))
        val b = listOf(snap(2, "2026-12-02", 50.0, invested = null))
        val combined = MultiAccountTrendCalculator.combine(listOf(a, b))

        assertEquals(90.0, combined[0].investedCapital!!, 1e-9)
        assertNull(combined[1].investedCapital)
    }

    @Test
    fun `沒有帳戶或都沒紀錄時是空的`() {
        assertEquals(emptyList<AssetSnapshot>(), MultiAccountTrendCalculator.combine(emptyList()))
        assertEquals(emptyList<AssetSnapshot>(), MultiAccountTrendCalculator.combine(listOf(emptyList())))
    }
}
