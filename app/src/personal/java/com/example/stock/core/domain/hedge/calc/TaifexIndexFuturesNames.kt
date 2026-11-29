package com.example.stock.core.domain.hedge.calc

/**
 * 指數期貨的保證金一覽表用中文名稱，不是代碼（卡 30，2026-11-22 實測）。這裡是期交所代碼 → 表上名稱的對照；
 * 要支援別的指數期貨就加在這裡。對照不到的代碼當作股票期貨，直接用代碼查股票期貨的表。
 */
object TaifexIndexFuturesNames {

    private val NAMES = mapOf(
        "TX" to "臺股期貨",
        "MTX" to "小型臺指",
        "TMF" to "微型臺指期貨"
    )

    /** 指數期貨回傳表上的中文名稱；不是指數期貨回傳 null */
    fun nameOf(quoteCode: String): String? = NAMES[quoteCode.trim().uppercase()]

    fun isIndexFutures(quoteCode: String): Boolean = nameOf(quoteCode) != null
}
