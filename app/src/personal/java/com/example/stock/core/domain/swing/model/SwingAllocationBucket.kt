package com.example.stock.core.domain.swing.model

/** 提領分配的一個項目（卡 41），比例單位 bp，所有項目合計必須是 10000 */
data class SwingAllocationBucket(
    val id: Long = 0L,
    val name: String,
    val ratioBp: Long,
    val sortOrder: Int
) {
    companion object {
        /** 試算表「波段收益分配」的預設項目 */
        val DEFAULTS: List<SwingAllocationBucket> = listOf(
            SwingAllocationBucket(name = "現金", ratioBp = 3000L, sortOrder = 0),
            SwingAllocationBucket(name = "現金美金", ratioBp = 3000L, sortOrder = 1),
            SwingAllocationBucket(name = "兩人基金", ratioBp = 1000L, sortOrder = 2),
            SwingAllocationBucket(name = "備用金", ratioBp = 1000L, sortOrder = 3),
            SwingAllocationBucket(name = "自由使用", ratioBp = 2000L, sortOrder = 4)
        )
    }
}
