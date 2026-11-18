package com.example.stock.core.domain.hedge.model

/**
 * 避險標的設定頁的全部資料。
 *
 * @param baseValue 避險基礎合計（元），只算有勾選的列
 */
data class HedgeSymbols(
    val groups: List<HedgeSymbolGroup>,
    val baseValue: Long
)
