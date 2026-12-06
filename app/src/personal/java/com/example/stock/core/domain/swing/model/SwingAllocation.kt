package com.example.stock.core.domain.swing.model

/** 提領分配的結果（卡 41） */
data class SwingAllocation(
    val lines: List<SwingAllocationLine>,
    /** 提領總和（各行加總） */
    val total: Long,
    /** 取整後剩餘 = M − 提領總和 */
    val remainder: Long
)
