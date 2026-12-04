package com.example.stock.core.domain.asset

/** 某一天的資產快照數值（卡 A3），算法與首頁寫快照相同 */
data class AssetSnapshotValues(
    val totalAssets: Double,
    val cashBalance: Double,
    /** 投入本金＝總資產 − 累積損益（雜項 12） */
    val investedCapital: Double
)
