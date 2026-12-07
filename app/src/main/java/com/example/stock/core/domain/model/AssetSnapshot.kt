package com.example.stock.core.domain.model

/**
 * 某帳戶某一天的總資產紀錄（業務模型），資產走勢圖用。雜項 26：和資料表的 AssetSnapshotEntity 分開，欄位與意思相同。
 *
 * @param date ISO 格式（yyyy-MM-dd），字串比較即可排序
 * @param investedCapital 投入本金＝總資產 − 累積損益；v28 以前寫入的舊資料為 null
 */
data class AssetSnapshot(
    val accountId: Long,
    val date: String,
    val totalAssets: Double,
    val cashBalance: Double,
    val investedCapital: Double? = null
)
