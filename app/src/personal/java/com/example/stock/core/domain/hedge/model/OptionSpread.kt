package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 一筆收租價差（卡 57，hedge.db 的 option_spread）。一列 = 一個價位組合：同履約價不管開幾組都算一列，組數填 [sets]。
 * 損益算在避險那個期貨帳戶（2026-12-14 決定）；不抓選擇權報價，未平倉不算未實現損益。
 *
 * @param sellStrike 賣方履約價（點，整數）
 * @param buyStrike 買方履約價（點，整數）。Call 要比賣方高、Put 要比賣方低
 * @param sets 組數，> 0
 * @param premiumTimes100 收到點數（淨權利金）×100：12 點 → 1200、0.5 點 → 50
 * @param closeDate 出場日（平倉或結算）；null = 未平倉
 * @param realizedPnl 淨已實現損益（元），抄期貨商、已扣手續費稅；平倉時一定要填，未平倉是 null
 * @param takeProfitDate 突破點位後賣現貨取利的日期；null = 還沒取利。每組只取利一次（未來人不建議重複取利）
 * @param takeProfitAmount 取利實收（元）；和 [takeProfitDate] 一起有或一起沒有
 * @param expiryDate 結算日（v19，2026-12-15）：新增時預設下一個週三，自己確認或修改（遇假日會延後，所以不從代號推算）；舊資料是 null
 * @param takeProfitSpendBp 記錄取利當時的取利可花比例（v36，2026-12-23：設定改比例不溯及既往）；還沒取利是 null
 * @param entry 開倉當時兩腳的點數、種類和手續費（v44）；null = v44 以前的紀錄。有值時 [premiumTimes100] 一定等於賣方 − 買方
 * @param settlementRatio 記錄平倉當時的分配比例（v36）；未平倉是 null。兩個比例都由 OptionRatioStamper 在存檔時填，畫面不用帶
 */
data class OptionSpread(
    val id: Long = 0L,
    val openDate: LocalDate,
    val type: OptionSpreadType,
    val sellStrike: Long,
    val buyStrike: Long,
    val sets: Long,
    val premiumTimes100: Long,
    val closeDate: LocalDate? = null,
    val realizedPnl: Long? = null,
    val takeProfitDate: LocalDate? = null,
    val takeProfitAmount: Long? = null,
    val note: String = "",
    val expiryDate: LocalDate? = null,
    val takeProfitSpendBp: Long? = null,
    val settlementRatio: OptionSettlementRatio? = null,
    val entry: OptionEntry? = null
) {
    val isOpen: Boolean get() = closeDate == null

    val hasTakenProfit: Boolean get() = takeProfitAmount != null

    /** 沒有記到比例時當成舊規則的 50% */
    val takeProfitSpendBpOrLegacy: Long get() = takeProfitSpendBp ?: LEGACY_TAKE_PROFIT_SPEND_BP

    /** 沒有記到比例時當成舊規則 */
    val settlementRatioOrLegacy: OptionSettlementRatio get() = settlementRatio ?: OptionSettlementRatio.LEGACY

    companion object {
        /** v36 以前的取利用的可花比例（2026-12-14 定的 50%），和 HedgeMigration35To36 補的值一樣 */
        const val LEGACY_TAKE_PROFIT_SPEND_BP = 5_000L
    }
}
