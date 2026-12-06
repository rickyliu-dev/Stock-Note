package com.example.stock.core.domain.quote

/** 從代號的樣子判斷是不是台股：數字開頭、4～7 碼大寫英數字（0050、00411A、020001）。美股代號是字母開頭 */
object TwSymbol {
    private val PATTERN = Regex("[0-9][0-9A-Z]{3,6}")

    /** Yahoo 的市場後綴：從搜尋結果選股新增的交易會存成 0050.TW、6488.TWO（雜項 13） */
    private val SUFFIX = Regex("\\.TWO?$")

    fun isTw(symbol: String): Boolean = PATTERN.matches(symbol)

    /** 去掉 .TW／.TWO 之後是台股就回傳台股代號，否則 null。0050 → 0050，0050.TW → 0050，AAPL → null */
    fun code(symbol: String): String? = symbol.replace(SUFFIX, "").takeIf(::isTw)

    /** 存進交易紀錄用的代號：台股一律存純代號（0050.TW → 0050），其他原樣（雜項 13） */
    fun normalize(symbol: String): String = code(symbol) ?: symbol
}
