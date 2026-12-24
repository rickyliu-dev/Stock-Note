package com.example.stock.core.data.hedge

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * other_asset 表（v38，2026-12-24）：自己新增的其他資產，一項一列；金額在 other_asset_value（不建外鍵）。
 * 刪除時只填 endDate，過去的日子還要算；「連過去一起刪」才真的刪掉兩張表的資料。
 */
@Entity(tableName = "other_asset")
data class OtherAssetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val name: String,
    /** 在 App 裡新增的那天，ISO 字串 yyyy-MM-dd */
    val createdOn: String,
    /** 從這天起不算（ISO 字串）；還在用是 null */
    val endDate: String?,
    /** 「這是現金」（v39）：金額增減都算出入金 */
    @ColumnInfo(defaultValue = "0")
    val isCash: Boolean = false
)

/** other_asset_value 表（v38，2026-12-24）：每次改的金額，一項一天一筆；從 date 起一直用到下一筆 */
@Entity(tableName = "other_asset_value", primaryKeys = ["assetId", "date"])
data class OtherAssetValueEntity(
    val assetId: Long,
    /** ISO 字串 yyyy-MM-dd；最早那筆就是「從哪天開始算」 */
    val date: String,
    /** 台幣金額（元） */
    val amount: Long
)
