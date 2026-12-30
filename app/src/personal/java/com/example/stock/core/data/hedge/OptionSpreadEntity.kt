package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * option_spread 表（v17，卡 57）：收租價差，一列 = 一個價位組合。
 * 不跟期貨部位綁在一起；之後拆出選擇權帳戶時再加帳戶欄位（AutoMigration）。
 * v19 加 expiryDate（結算日），手寫 HedgeMigration18To19。
 * v36 加四個比例欄位（記錄當時的分配比例，設定改比例不溯及既往），手寫 HedgeMigration35To36。
 * v44 加開倉當時的兩腳點數、種類、每口手續費（最大獲利扣掉手續費和稅），手寫 HedgeMigration43To44。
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
    val expiryDate: String? = null,
    /** 記錄取利當時的取利可花比例（bp，v36）；還沒取利是 null */
    val takeProfitSpendBp: Long? = null,
    /** 記錄平倉當時的租金留存比例（bp，v36）；未平倉是 null */
    val rentKeepBp: Long? = null,
    /** 記錄平倉當時的租金買回比例（bp，v36）；未平倉是 null */
    val rentBuyBackBp: Long? = null,
    /** 記錄平倉當時，退回的預留金的可花比例（bp，v36）；已平倉而這欄是 null = 舊規則，預留金和租金一起分三份 */
    val reserveSpendBp: Long? = null,
    /** 賣方那一腳收的點數 ×100（v44）；以下四欄一起有或一起是 null，null = v44 以前的紀錄 */
    val sellPremiumTimes100: Long? = null,
    /** 買方那一腳付的點數 ×100（v44） */
    val buyPremiumTimes100: Long? = null,
    /** WEDNESDAY／FRIDAY／MONTHLY（v44） */
    val expiryKind: String? = null,
    /** 開倉當時的每口手續費（元，v44） */
    val feePerLot: Long? = null
)
