package com.example.stock.core.domain.market

/** 上市（tse）或上櫃（otc） */
enum class MarketBoard(val code: String) {
    TSE("tse"),
    OTC("otc")
}
