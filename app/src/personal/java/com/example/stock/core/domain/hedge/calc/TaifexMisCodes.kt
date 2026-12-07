package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.TaifexMisProduct

/**
 * 契約設定的期交所代碼（日行情用的 quoteCode）→ MIS 商品代號（雜項 24 第二段，2026-12-07 實測）。
 *
 * 小型 0050 期貨（SRF）在 MIS 查不到，用標準型「臺灣 50 ETF 期貨」（NYF）代替：標的都是 0050，價格相同、乘數不同
 * （2026-12-07 使用者確認）。沒有對照的契約不抓盤中價，照舊用日行情。
 */
object TaifexMisCodes {

    private val PRODUCTS = mapOf(
        "TX" to TaifexMisProduct(cid = "TXF", kindId = "1"),
        "MTX" to TaifexMisProduct(cid = "MXF", kindId = "1"),
        "TMF" to TaifexMisProduct(cid = "TMF", kindId = "1"),
        "SRF" to TaifexMisProduct(cid = "NYF", kindId = "5")
    )

    /** @param quoteCode 契約設定的期交所代碼（已轉大寫、去空白） */
    fun productFor(quoteCode: String): TaifexMisProduct? = PRODUCTS[quoteCode.trim().uppercase()]
}
