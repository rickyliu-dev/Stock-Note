package com.example.stock.core.domain.totalasset

import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.hedge.model.HedgeInputException
import kotlinx.datetime.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** 手動補整體資產紀錄（2026-12-22）：合併、篩選、檢查 */
class TotalAssetHistoryTest {

    private fun day(d: Int) = LocalDate(2026, 12, d)

    private fun recorded(d: Int, total: Long) =
        TotalAssetSnapshot(date = day(d), futuresEquity = 10L, cash = 20L, stockValue = total - 30L, debt = 0L)

    @Test
    fun `手動紀錄變成只有合計和負債的點`() {
        val point = TotalAssetManualEntry(day(1), total = 2_000_000L, debt = 800_000L).toSnapshot()

        assertTrue(point.manual)
        assertEquals(2_000_000L, point.total)
        assertEquals(1_200_000L, point.net)
        assertEquals(800_000L, point.debt)
    }

    @Test
    fun `合併後由舊到新，同一天用手動那筆`() {
        val merged = TotalAssetHistory.merge(
            recorded = listOf(recorded(5, 100L), recorded(10, 200L)),
            manual = listOf(TotalAssetManualEntry(day(10), 999L, 0L), TotalAssetManualEntry(day(1), 50L, 0L))
        )

        assertEquals(listOf(day(1), day(5), day(10)), merged.map { it.date })
        assertEquals(listOf(true, false, true), merged.map { it.manual })
        assertEquals(999L, merged.last().total)
    }

    @Test
    fun `沒有手動紀錄時就是自動紀錄`() {
        val recordedList = listOf(recorded(5, 100L))
        assertEquals(recordedList, TotalAssetHistory.merge(recordedList, emptyList()))
    }

    @Test
    fun `篩選全部、自動、手動`() {
        val merged = TotalAssetHistory.merge(
            recorded = listOf(recorded(5, 100L), recorded(10, 200L)),
            manual = listOf(TotalAssetManualEntry(day(10), 999L, 0L), TotalAssetManualEntry(day(1), 50L, 0L))
        )

        assertEquals(3, TotalAssetHistory.filter(merged, TotalAssetHistoryFilter.ALL).size)
        assertEquals(listOf(day(5)), TotalAssetHistory.filter(merged, TotalAssetHistoryFilter.AUTO).map { it.date })
        assertEquals(listOf(day(1), day(10)), TotalAssetHistory.filter(merged, TotalAssetHistoryFilter.MANUAL).map { it.date })
    }

    @Test
    fun `今天和以前可以記，明天不行`() {
        TotalAssetHistory.validate(TotalAssetManualEntry(day(22), 1L, 0L), today = day(22))
        TotalAssetHistory.validate(TotalAssetManualEntry(LocalDate(2025, 1, 25), 1L, 0L), today = day(22))
        assertThrows(HedgeInputException::class.java) {
            TotalAssetHistory.validate(TotalAssetManualEntry(day(23), 1L, 0L), today = day(22))
        }
    }

    @Test
    fun `負數和太大的金額不行`() {
        assertThrows(HedgeInputException::class.java) {
            TotalAssetHistory.validate(TotalAssetManualEntry(day(1), -1L, 0L), today = day(22))
        }
        assertThrows(HedgeInputException::class.java) {
            TotalAssetHistory.validate(TotalAssetManualEntry(day(1), 1L, -1L), today = day(22))
        }
        assertThrows(HedgeInputException::class.java) {
            TotalAssetHistory.validate(TotalAssetManualEntry(day(1), TotalAssetHistory.MAX_AMOUNT + 1, 0L), today = day(22))
        }
    }

    @Test
    fun `沒填負債用負債紀錄推回那天，填 0 就是 0`() {
        val loan = DebtRecord(type = DebtType.PLEDGE, name = "測試", principal = 300_000L, annualRatePpm = 30_000L, startDate = day(5))
        val points = TotalAssetCalculator.fillMissingDebt(
            TotalAssetHistory.merge(
                emptyList(),
                listOf(
                    TotalAssetManualEntry(day(1), 1_000_000L, null),
                    TotalAssetManualEntry(day(10), 1_000_000L, null),
                    TotalAssetManualEntry(day(11), 1_000_000L, 0L)
                )
            ),
            listOf(loan)
        )
        // 5 號借到 10 號：借款加 5 天利息 123
        assertEquals(listOf(0L, 300_123L, 0L), points.map { it.debt })
        assertEquals(listOf(true, true, false), points.map { it.debtEstimated })
        assertEquals(699_877L, points[1].net)
    }

    @Test
    fun `負債 0 時淨值等於資產合計`() {
        val entry = TotalAssetManualEntry(day(1), 1_000L, 0L)
        assertEquals(1_000L, entry.toSnapshot().net)
        assertFalse(recorded(5, 100L).manual)
    }
}
