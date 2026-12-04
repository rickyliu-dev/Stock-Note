package com.example.stock.core.domain.asset

/**
 * 資產走勢的一個點（雜項 12）。
 *
 * @param date ISO 日期（yyyy-MM-dd）
 * @param totalAssets 當天總資產
 * @param investedCapital 當天投入本金＝總資產 − 累積損益；v28 以前的舊資料為 null
 */
data class AssetHistoryPoint(
    val date: String,
    val totalAssets: Double,
    val investedCapital: Double?
) {
    /** 當天累積損益；沒有投入本金的舊資料為 null */
    val cumulativeProfit: Double? get() = investedCapital?.let { totalAssets - it }
}
