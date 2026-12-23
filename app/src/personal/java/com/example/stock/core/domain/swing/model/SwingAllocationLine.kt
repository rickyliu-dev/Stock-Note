package com.example.stock.core.domain.swing.model

/** 某一季提領分配的一行（卡 41）：amount = floor(M × ratioBp / 10000) */
data class SwingAllocationLine(
    val name: String,
    val ratioBp: Long,
    val sortOrder: Int,
    val amount: Long
)

/** 這一季結算當時的分配項目：修改舊的一季時照它重算，不看現在的設定（2026-12-23） */
fun List<SwingAllocationLine>.toBuckets(): List<SwingAllocationBucket> =
    map { SwingAllocationBucket(name = it.name, ratioBp = it.ratioBp, sortOrder = it.sortOrder) }
