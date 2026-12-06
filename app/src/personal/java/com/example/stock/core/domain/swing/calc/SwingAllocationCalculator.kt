package com.example.stock.core.domain.swing.calc

import com.example.stock.core.domain.swing.model.SwingAllocation
import com.example.stock.core.domain.swing.model.SwingAllocationBucket
import com.example.stock.core.domain.swing.model.SwingAllocationLine
import com.example.stock.core.domain.swing.model.SwingInputException
import java.math.BigDecimal
import java.math.RoundingMode

/** 把本季實際提領 M 依比例拆到各項目（卡 41），每項 floor 取整，同試算表的 FLOOR */
object SwingAllocationCalculator {

    const val TOTAL_BP = 10_000L

    fun allocate(withdrawn: Long, buckets: List<SwingAllocationBucket>): SwingAllocation {
        val lines = buckets.sortedBy { it.sortOrder }.map { bucket ->
            SwingAllocationLine(
                name = bucket.name,
                ratioBp = bucket.ratioBp,
                sortOrder = bucket.sortOrder,
                amount = BigDecimal(withdrawn)
                    .multiply(BigDecimal(bucket.ratioBp))
                    .divide(BigDecimal(TOTAL_BP))
                    .setScale(0, RoundingMode.FLOOR)
                    .toLong()
            )
        }
        val total = lines.sumOf { it.amount }
        return SwingAllocation(lines = lines, total = total, remainder = withdrawn - total)
    }

    /** 設定頁儲存前檢查：至少一項、名稱不空白不重複、比例大於 0、合計 100% */
    fun validateBuckets(buckets: List<SwingAllocationBucket>) {
        if (buckets.isEmpty()) throw SwingInputException("至少要有一個分配項目")
        if (buckets.any { it.name.isBlank() }) throw SwingInputException("分配項目的名稱不能空白")
        if (buckets.map { it.name.trim() }.toSet().size != buckets.size) throw SwingInputException("分配項目的名稱不能重複")
        if (buckets.any { it.ratioBp <= 0L }) throw SwingInputException("每個分配項目的比例都要大於 0")
        val sum = buckets.sumOf { it.ratioBp }
        if (sum != TOTAL_BP) {
            throw SwingInputException("比例合計必須是 100%，目前是 ${BigDecimal(sum).movePointLeft(2).stripTrailingZeros().toPlainString()}%")
        }
    }
}
