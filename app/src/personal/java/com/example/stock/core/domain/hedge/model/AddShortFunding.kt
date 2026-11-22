package com.example.stock.core.domain.hedge.model

/**
 * 加空單的資金參考（架構 6.9「加空」各列，卡 29）。只有建議口數 > 目前口數時才有。金額單位都是元。
 *
 * @param suggestedAddLots 建議要加的口數
 * @param affordableAddLots 資金夠的話實際可以加的口數（不夠就少加一口，直到夠或 0 口）
 * @param marginPerLot 每口原始保證金；0 代表契約設定還沒輸入，無法試算
 * @param requiredForSuggested 加 [suggestedAddLots] 口所需資金 = 口數 × 每口原始保證金 × 維持率基準 ÷ 100
 * @param requiredForAffordable 加 [affordableAddLots] 口所需資金
 * @param available 加空可動用資金 = 現金合計 ＋ 期貨帳戶可出金金額
 * @param sellCap 可賣出 sellSymbol 的參考上限 = 持股市值 × 賣出上限比例
 * @param toSell 為了加 [affordableAddLots] 口要賣出的金額
 * @param shortfall 加 [suggestedAddLots] 口還差多少（0 代表夠）
 * @param reserveTargetAfter 加 [affordableAddLots] 口後的 T =（原始保證金 ＋ 新增口數 × 每口原始保證金）× 倍數
 */
data class AddShortFunding(
    val suggestedAddLots: Long,
    val affordableAddLots: Long,
    val marginPerLot: Long,
    val requiredForSuggested: Long,
    val requiredForAffordable: Long,
    val available: Long,
    val sellCap: Long,
    val toSell: Long,
    val shortfall: Long,
    val reserveTargetAfter: Long
) {
    /** 契約的每口原始保證金還是 0：算不出所需資金 */
    val isMarginPerLotMissing: Boolean get() = marginPerLot <= 0L
}
