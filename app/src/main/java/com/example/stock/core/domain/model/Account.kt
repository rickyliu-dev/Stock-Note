package com.example.stock.core.domain.model

/**
 * 帳戶（業務模型）。雜項 26：和資料表的 AccountEntity 分開，畫面與 domain 用這個，欄位與意思相同。
 *
 * @param isCashManagementEnabled 有沒有開現金管理（現金餘額、入出金）
 */
data class Account(
    val id: Long = 0L,
    val name: String,
    val currency: String = "TWD",
    val initialBalance: Double = 0.0,
    val note: String = "",
    val isCashManagementEnabled: Boolean = false
)
