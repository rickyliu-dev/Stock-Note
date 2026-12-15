package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * option_spread 表（v17，卡 57）：收租價差，一列 = 一個價位組合。
 * 不跟期貨部位綁在一起；之後拆出選擇權帳戶時再加帳戶欄位（AutoMigration）。
 * v19 加 expiryDate（結算日），手寫 HedgeMigration18To19。
 */
@Entity(tableName = "option_spread")
data class OptionSpreadEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    /** ISO 日期 */
    val openDate: String,
    /** CALL（Bear Call）／PUT（Bull Put） */
    val type: String,
    /** 賣方履約價（點） */
    val sellStrike: Long,
    /** 買方履約價（點） */
    val buyStrike: Long,
    val sets: Long,
    /** 收到點數 ×100 */
    val premiumTimes100: Long,
    /** ISO 日期；null = 未平倉 */
    val closeDate: String?,
    /** 淨已實現損益（元）；未平倉是 null */
    val realizedPnl: Long?,
    /** 取利日 ISO；null = 還沒取利 */
    val takeProfitDate: String?,
    /** 取利實收（元）；null = 還沒取利 */
    val takeProfitAmount: Long?,
    val note: String,
    /** 結算日 ISO（v19）；舊資料是 null */
    val expiryDate: String? = null
)
