package com.example.stock.core.domain.lot

/**
 * 一筆買入目前還在手上的部分
 * @param buyId 對應的買入交易 id，明細頁用它把預估損益放到那一筆卡片上
 * @param shares 還沒被賣出沖銷的股數 (配股、分割後會跟著調整)
 * @param unitCost 每股成本 (含買進手續費，配股、分割、減資後會跟著調整)
 */
data class OpenLot(
    val buyId: Long,
    val shares: Double,
    val unitCost: Double
) {
    val cost: Double get() = shares * unitCost
}
