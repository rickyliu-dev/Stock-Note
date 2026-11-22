package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.Instant

/**
 * 資金試算用的手動輸入金額（輔助 A），只存最新值。
 *
 * @param demandDeposit 活存（元）
 * @param shortProfitUnspent 空單取利未買餘額（元）
 */
data class HedgeCashBalance(
    val demandDeposit: Long,
    val shortProfitUnspent: Long,
    val updatedAt: Instant
)
