package com.example.stock.core.domain.hedge.model

/**
 * 開倉當時兩腳的成交點數、種類和手續費（v44，2026-12-30），用來把最大獲利扣掉手續費和稅。
 * 四個值一起有或一起沒有；v44 以前的紀錄整個是 null，最大獲利照舊不扣。
 *
 * @param sellPremiumTimes100 賣方那一腳收的點數 ×100
 * @param buyPremiumTimes100 買方那一腳付的點數 ×100
 * @param kind 週三選／週五選／月選
 * @param feePerLot 開倉當時的每口手續費（元）；存在這組上，之後改設定不影響
 */
data class OptionEntry(
    val sellPremiumTimes100: Long,
    val buyPremiumTimes100: Long,
    val kind: OptionExpiryKind,
    val feePerLot: Long
) {
    /** 收到點數（淨權利金）×100 = 賣方 − 買方 */
    val netPremiumTimes100: Long get() = sellPremiumTimes100 - buyPremiumTimes100
}
