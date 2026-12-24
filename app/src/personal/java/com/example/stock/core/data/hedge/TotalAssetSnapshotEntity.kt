package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * total_asset_snapshot 表（v25，2026-12-18）：整體資產每天一筆，主鍵 date（同一天再存就覆蓋）。
 * 三項分開存，之後想看組成或改算法時還查得到。自己新增的其他資產不存在這裡，讀的時候照 other_asset_value 加上去。
 */
@Entity(tableName = "total_asset_snapshot")
data class TotalAssetSnapshotEntity(
    /** ISO 字串 yyyy-MM-dd */
    @PrimaryKey
    val date: String,
    /** 期貨權益數（元） */
    val futuresEquity: Long,
    /** 選的帳戶現金合計（元） */
    val cash: Long,
    /** 選的帳戶股票現值合計（元） */
    val stockValue: Long,
    /** 當天有沒有權益數紀錄（0／1）；沒有時 futuresEquity 存 0 */
    val hasFuturesEquity: Boolean,
    /** 當天質押＋貸款剩餘合計（元，v26 加）；v26 以前存的是 null */
    val debt: Long? = null
)

/**
 * total_asset_config 表（v25）：只有一列（id = 1），記整體資產選了哪些帳戶。
 * selectedAccountIds 是逗號分隔的帳戶 id；null 代表還沒選過（預設全部新台幣帳戶），空字串代表一個都沒選。
 */
@Entity(tableName = "total_asset_config")
data class TotalAssetConfigEntity(
    @PrimaryKey
    val id: Long = SINGLE_ROW_ID,
    val selectedAccountIds: String?
) {
    companion object {
        const val SINGLE_ROW_ID = 1L
    }
}

/**
 * total_asset_manual 表（v31，2026-12-22）：自己補的過去整體資產紀錄，主鍵 date（一天一筆）。
 * 和 total_asset_snapshot 分開放，App 每天自動存的時候不會蓋掉；同一天兩邊都有時畫面用這筆。
 */
@Entity(tableName = "total_asset_manual")
data class TotalAssetManualEntity(
    /** ISO 字串 yyyy-MM-dd */
    @PrimaryKey
    val date: String,
    /** 資產合計（元，不扣負債） */
    val total: Long,
    /** 負債（質押＋貸款）合計（元）；沒填是 null（v38 起），用負債紀錄推回那天 */
    val debt: Long?
)
