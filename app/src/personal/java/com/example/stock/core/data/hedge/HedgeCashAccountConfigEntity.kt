package com.example.stock.core.data.hedge

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * hedge_cash_account_config 表（v7，卡 29）：哪些核心帳戶的現金算進避險備用金池。
 *
 * accountId 對應核心 accounts.id，兩個資料庫之間無法建外鍵；刪除帳戶時由 HedgeAccountDeletionHook 一併刪除。
 * 沒有資料列的帳戶視為不勾。
 */
@Entity(tableName = "hedge_cash_account_config")
data class HedgeCashAccountConfigEntity(
    @PrimaryKey
    val accountId: Long,
    @ColumnInfo(defaultValue = "0")
    val includeInPool: Boolean = false
)
