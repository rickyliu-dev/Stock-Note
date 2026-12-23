package com.example.stock.core.data.hedge

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * futures_cash_transfer 表（v14，卡 56）：期貨出入金紀錄，和核心現金帳戶的入金／出金成對記錄。
 * cashAccountId 對應核心帳戶，不建外鍵；核心刪帳戶時不刪這張表（之後卡 42 推估權益數要用）。
 */
@Entity(tableName = "futures_cash_transfer")
data class FuturesCashTransferEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    /** ISO 日期 */
    val date: String,
    /** WITHDRAW（期貨出金 → 現金帳戶入金）／DEPOSIT（現金帳戶出金 → 期貨入金） */
    val direction: String,
    /** 元，> 0 */
    val amount: Long,
    val cashAccountId: Long,
    /** 核心那筆交易的 id；核心那筆被刪掉時保留原值；空單取利全部進獎勵帳戶時沒有核心那筆（null） */
    val coreTransactionId: Long?,
    val note: String,
    /** v16（說明書 v0.11）：空單取利出金轉進獎勵帳戶的金額（元）；一般出入金是 0。核心那筆金額 = amount − rewardAmount */
    @ColumnInfo(defaultValue = "0")
    val rewardAmount: Long = 0L,
    /** v36：記錄當時的空單取利獎勵 X（0–100），改規則的 X 不影響這筆；不是空單取利時是 null */
    val rewardPct: Long? = null
)
