package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionSettlementRatio
import com.example.stock.core.domain.hedge.model.OptionSpread

/**
 * 把分配比例記在事件發生的那一組上（2026-12-23 Ricky：設定改比例不溯及既往）。
 *
 * - 這次才記錄取利／平倉：記下現在設定的比例。
 * - 本來就有取利／已平倉，只是改金額、日期、備註：保留當時的比例。
 * - 取消取利或改回未平倉：比例清掉，之後重新記錄算新的一次。
 *
 * 呼叫端傳進來的比例一律不採用，只看資料庫裡原本那筆，畫面不用負責帶。
 */
object OptionRatioStamper {

    /** @param previous 資料庫裡原本那筆；新增時是 null */
    fun stamp(spread: OptionSpread, previous: OptionSpread?, config: OptionRentConfig): OptionSpread = spread.copy(
        takeProfitSpendBp = when {
            !spread.hasTakenProfit -> null
            previous?.hasTakenProfit == true -> previous.takeProfitSpendBpOrLegacy
            else -> config.takeProfitSpendBp
        },
        settlementRatio = when {
            spread.isOpen -> null
            previous != null && !previous.isOpen -> previous.settlementRatioOrLegacy
            else -> OptionSettlementRatio.from(config)
        }
    )
}
