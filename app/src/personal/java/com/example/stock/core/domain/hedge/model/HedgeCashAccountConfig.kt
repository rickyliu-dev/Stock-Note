package com.example.stock.core.domain.hedge.model

/**
 * 某個核心帳戶的現金是否算進避險備用金池（架構 5.10，卡 29）。沒設定過的帳戶視為不勾。
 */
data class HedgeCashAccountConfig(
    val accountId: Long,
    val includeInPool: Boolean
)
