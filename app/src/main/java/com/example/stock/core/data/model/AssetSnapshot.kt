package com.example.stock.core.data.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import kotlinx.datetime.minus

/**
 * 每個帳戶每天一筆的總資產紀錄，供資產走勢圖使用
 * 同一天重複記錄時會覆蓋，保留當天最後一次計算的結果
 */
@Entity(
    tableName = "asset_snapshots",
    primaryKeys = ["accountId", "date"],
    foreignKeys = [
        ForeignKey(
            entity = Account::class,
            parentColumns = ["id"],
            childColumns = ["accountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("accountId")]
)
data class AssetSnapshot(
    val accountId: Long,
    // ISO 格式 (yyyy-MM-dd)，與交易紀錄的日期格式相同，字串比較即可排序
    val date: String,
    val totalAssets: Double,
    val cashBalance: Double,
    // 投入本金＝總資產 − 累積損益（雜項 12，v28 新增）；v28 以前寫入的舊資料為 null
    val investedCapital: Double? = null
)
