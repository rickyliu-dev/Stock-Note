package com.example.stock.core.domain.hedge.model

/**
 * 期交所 MIS 查詢一個商品需要的代號（雜項 24 第二段）。
 *
 * @param cid getQuoteList 的 CID，也是 SymbolID 的前三碼（例如 TXF → TXFL6-F）
 * @param kindId getQuoteList 的 KindID（指數期貨 1、ETF 期貨 5）
 */
data class TaifexMisProduct(
    val cid: String,
    val kindId: String
)
