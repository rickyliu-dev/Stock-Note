package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 期貨契約設定（避險功能架構 5.2）。
 *
 * @param code 契約代碼：SRF、TMF、MTX、TX
 * @param multiplier 契約乘數：每 1 元（或 1 點）價格對應的金額
 * @param originalMarginPerLot 每口原始保證金（元）；0 代表還沒輸入。卡 30 起可從期交所自動更新
 * @param proxySymbol 沒有手動現價時，用哪個現貨代號的報價概估；null 代表不概估
 * @param quoteCode 期交所日行情裡的契約代碼（卡 3-6）；null 代表不自動抓。
 *        預設四個契約的值由資料庫寫入（HedgeMigration5To6、FuturesContractSpecDao.insertDefaultsIfEmpty），和 code 相同
 * @param marginAutoUpdate 按更新時是否用期交所公告的原始保證金蓋掉（卡 30）；期貨商收得比期交所高時關掉
 * @param marginDate [originalMarginPerLot] 來自期交所的公告日期；null 代表手動輸入
 * @param feePerLot 每口手續費（元，進場、出場各收一次），期貨商給的固定金額；0 代表沒設定（卡 31）
 * @param taxRatePpm 期交稅率，百萬分之幾（十萬分之二 = 20）；價格 × 乘數 × 口數 × 稅率（卡 31）
 */
data class FuturesContractSpec(
    val code: String,
    val displayName: String,
    val multiplier: Long,
    val originalMarginPerLot: Long = 0L,
    val proxySymbol: String? = null,
    val quoteCode: String? = null,
    val marginAutoUpdate: Boolean = true,
    val marginDate: LocalDate? = null,
    val feePerLot: Long = 0L,
    val taxRatePpm: Long = DEFAULT_TAX_RATE_PPM
) {
    companion object {
        /** 股價指數期貨、股票期貨（含 ETF 期貨）的期交稅率：十萬分之二 */
        const val DEFAULT_TAX_RATE_PPM = 20L

        /** 表是空的時候寫入的預設契約；每口原始保證金先填 0，由使用者自己輸入 */
        val DEFAULTS = listOf(
            FuturesContractSpec(code = "SRF", displayName = "小型 0050 期貨", multiplier = 1000L, proxySymbol = "0050"),
            FuturesContractSpec(code = "TMF", displayName = "微台", multiplier = 10L),
            FuturesContractSpec(code = "MTX", displayName = "小台", multiplier = 50L),
            FuturesContractSpec(code = "TX", displayName = "大台", multiplier = 200L)
        )
    }
}
