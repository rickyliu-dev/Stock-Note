package com.example.stock.core.domain.hedge.model

/** 避險標的設定頁依帳戶分組後的一組 */
data class HedgeSymbolGroup(
    val accountId: Long,
    val accountName: String,
    val rows: List<HedgeSymbolRow>
)
