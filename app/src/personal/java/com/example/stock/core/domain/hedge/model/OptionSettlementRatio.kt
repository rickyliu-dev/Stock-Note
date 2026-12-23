package com.example.stock.core.domain.hedge.model

/**
 * 一組價差記錄平倉當下的分配比例（2026-12-23 Ricky：設定改比例不溯及既往），存在那一組上，之後改設定不會變。
 *
 * @param rentKeepBp 租金留存（下次虧損準備）的比例
 * @param rentBuyBackBp 租金買回現貨的比例；可花拿剩下的
 * @param reserveSpendBp 退回的預留金裡可花的比例，其餘買回現貨；
 *   null = v36 以前平倉的舊規則：退回的預留金和租金加在一起照上面兩個比例分三份
 */
data class OptionSettlementRatio(
    val rentKeepBp: Long,
    val rentBuyBackBp: Long,
    val reserveSpendBp: Long?
) {
    companion object {
        /** v36 以前平倉的組用的比例（2026-12-14 定的 1/3、1/3、剩下的），和 HedgeMigration35To36 補的值一樣 */
        val LEGACY = OptionSettlementRatio(rentKeepBp = 3_333L, rentBuyBackBp = 3_333L, reserveSpendBp = null)

        /** 現在設定的比例：退回的預留金也是取利來的錢，跟著取利可花比例 */
        fun from(config: OptionRentConfig) = OptionSettlementRatio(
            rentKeepBp = config.rentKeepBp,
            rentBuyBackBp = config.rentBuyBackBp,
            reserveSpendBp = config.takeProfitSpendBp
        )
    }
}
