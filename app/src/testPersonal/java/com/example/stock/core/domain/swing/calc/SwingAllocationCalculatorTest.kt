package com.example.stock.core.domain.swing.calc

import com.example.stock.core.domain.swing.model.SwingAllocationBucket
import com.example.stock.core.domain.swing.model.SwingInputException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

/** 預期值來自試算表「波段收益分配」2026 Q3 的提領分配 */
class SwingAllocationCalculatorTest {

    @Test
    fun `2026 Q3 提領 724 依預設比例分配 取整後剩 2`() {
        val allocation = SwingAllocationCalculator.allocate(724L, SwingAllocationBucket.DEFAULTS)

        assertEquals(listOf("現金", "現金美金", "兩人基金", "備用金", "自由使用"), allocation.lines.map { it.name })
        assertEquals(listOf(217L, 217L, 72L, 72L, 144L), allocation.lines.map { it.amount })
        assertEquals(722L, allocation.total)
        assertEquals(2L, allocation.remainder)
    }

    @Test
    fun `依排序輸出`() {
        val buckets = listOf(
            SwingAllocationBucket(name = "B", ratioBp = 4_000L, sortOrder = 1),
            SwingAllocationBucket(name = "A", ratioBp = 6_000L, sortOrder = 0)
        )

        assertEquals(listOf("A", "B"), SwingAllocationCalculator.allocate(100L, buckets).lines.map { it.name })
    }

    @Test
    fun `提領 0 時每項都是 0`() {
        val allocation = SwingAllocationCalculator.allocate(0L, SwingAllocationBucket.DEFAULTS)

        assertEquals(0L, allocation.total)
        assertEquals(0L, allocation.remainder)
    }

    @Test
    fun `預設項目合計百分之百通過檢查`() {
        SwingAllocationCalculator.validateBuckets(SwingAllocationBucket.DEFAULTS)
    }

    @Test
    fun `比例合計不是百分之百時丟出錯誤並顯示目前合計`() {
        val buckets = SwingAllocationBucket.DEFAULTS.dropLast(1)

        val error = assertThrows(SwingInputException::class.java) { SwingAllocationCalculator.validateBuckets(buckets) }
        assertEquals("比例合計必須是 100%，目前是 80%", error.reason)
    }

    @Test
    fun `沒有項目 名稱空白 名稱重複 比例為 0 都不合法`() {
        val ok = SwingAllocationBucket(name = "A", ratioBp = 10_000L, sortOrder = 0)
        assertThrows(SwingInputException::class.java) { SwingAllocationCalculator.validateBuckets(emptyList()) }
        assertThrows(SwingInputException::class.java) {
            SwingAllocationCalculator.validateBuckets(listOf(ok.copy(name = " ")))
        }
        assertThrows(SwingInputException::class.java) {
            SwingAllocationCalculator.validateBuckets(
                listOf(ok.copy(ratioBp = 5_000L), ok.copy(name = "A ", ratioBp = 5_000L, sortOrder = 1))
            )
        }
        assertThrows(SwingInputException::class.java) {
            SwingAllocationCalculator.validateBuckets(listOf(ok, ok.copy(name = "B", ratioBp = 0L, sortOrder = 1)))
        }
    }
}
