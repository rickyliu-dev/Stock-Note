package com.example.stock.core.domain.swing.model

/** 某一季提領分配的一行（卡 41）：amount = floor(M × ratioBp / 10000) */
data class SwingAllocationLine(
    val name: String,
    val ratioBp: Long,
    val sortOrder: Int,
    val amount: Long
)
