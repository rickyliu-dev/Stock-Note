package com.example.stock.core.domain.dividend

/** 配息提醒比對代號用 */
object DividendSymbols {

    /** 去掉 .TW、.TWO 這類後綴、轉大寫，現貨代號和預告表的代號才比得起來 */
    fun normalize(symbol: String): String = symbol.trim().substringBefore('.').uppercase()
}
