package com.example.stock.core.domain.hedge.model

/**
 * 期貨契約設定（避險功能架構 5.2）。
 *
 * @param code 契約代碼：SRF、TMF、MTX、TX
 * @param multiplier 契約乘數：每 1 元（或 1 點）價格對應的金額
 * @param originalMarginPerLot 每口原始保證金（元），手動更新；0 代表還沒輸入
 * @param proxySymbol 沒有手動現價時，用哪個現貨代號的報價概估；null 代表不概估
 * @param quoteCode 期交所日行情裡的契約代碼（卡 3-6）；null 代表不自動抓。
 *        預設四個契約的值由資料庫寫入（HedgeMigration5To6、FuturesContractSpecDao.insertDefaultsIfEmpty），和 code 相同
 */
data class FuturesContractSpec(
    val code: String,
    val displayName: String,
    val multiplier: Long,
    val originalMarginPerLot: Long = 0L,
    val proxySymbol: String? = null,
    val quoteCode: String? = null
) {
    companion object {
        /** 表是空的時候寫入的預設契約；每口原始保證金先填 0，由使用者自己輸入 */
        val DEFAULTS = listOf(
            FuturesContractSpec(code = "SRF", displayName = "小型 0050 期貨", multiplier = 1000L, proxySymbol = "0050"),
            FuturesContractSpec(code = "TMF", displayName = "微台", multiplier = 10L),
            FuturesContractSpec(code = "MTX", displayName = "小台", multiplier = 50L),
            FuturesContractSpec(code = "TX", displayName = "大台", multiplier = 200L)
        )
    }
}
