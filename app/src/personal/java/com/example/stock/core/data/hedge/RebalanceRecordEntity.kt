package com.example.stock.core.data.hedge

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * rebalance_record 表：再平衡紀錄（含「檢查後決定不動」）。
 * 最新一筆的 weightedBaseValue 就是「上次再平衡時的加權市值」，之後的市值變動從它起算。
 */
@Entity(tableName = "rebalance_record")
data class RebalanceRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val date: String,
    /** INITIAL／VALUE_MOVE／SETTLEMENT */
    val reason: String,
    /** 當時的避險基礎（元） */
    val weightedBaseValue: Long,
    /** 調整後的淨空單名目（元） */
    val shortNotional: Long,
    val lotsBefore: Long,
    val lotsAfter: Long,
    /** 調整前的比例（bp）；無法推算時為 null */
    val ratioBeforeBp: Long?,
    /** 調整後的比例（bp） */
    val ratioAfterBp: Long,
    val note: String,
    // v13（卡 55）：舊紀錄是 null
    /** 當時的現貨實際市值（元，不乘權重，範圍同避險基礎） */
    val actualMarketValue: Long? = null,
    /** 參考契約當下的現價 ×100；多種契約的空單並存或沒有空單時 null */
    val shortPriceTimes100: Long? = null
)
