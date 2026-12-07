package com.example.stock.core.domain.model

import kotlinx.serialization.Serializable
import kotlinx.datetime.LocalDate

/**
 * 用於 UI 顯示的交易資料類別 (與 DB Entity 隔離)
 */
@Serializable
data class TransactionItem(
    val id: Long,
    val accountId: Long = 1L,
    val type: TransactionType,
    val symbol: String,
    val name: String,
    val price: Double,
    val shares: Int,
    val date: LocalDate,
    val fee: Double,
    val tax: Double = 0.0,
    val note: String,
    val dividend: Double,
    val total: Double,
    val participatingShares: Int
)
