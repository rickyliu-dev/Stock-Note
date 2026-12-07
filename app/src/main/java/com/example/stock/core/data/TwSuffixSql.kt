package com.example.stock.core.data


/**
 * 去掉台股代號 Yahoo 後綴（.TW／.TWO）的 SQL 片段（雜項 13），StockDatabase 與 HedgeDatabase 的遷移共用。
 * 只處理數字開頭的代號（台股），與 `TwSymbol.code()` 的判斷一致；美股、加密貨幣不動。
 */
object TwSuffixSql {

    /** 欄位是不是「數字開頭、結尾 .TW 或 .TWO」 */
    fun isSuffixed(column: String): String =
        "($column GLOB '[0-9]*.TW' OR $column GLOB '[0-9]*.TWO')"

    /** 去掉後綴後的值（沒有後綴時原樣） */
    fun stripped(column: String): String =
        "(CASE WHEN $column GLOB '[0-9]*.TWO' THEN substr($column, 1, length($column) - 4) " +
            "WHEN $column GLOB '[0-9]*.TW' THEN substr($column, 1, length($column) - 3) " +
            "ELSE $column END)"
}
