package com.example.stock.feature.hedge.overview

import com.example.stock.core.domain.hedge.model.ComboContract
import com.example.stock.core.domain.hedge.model.ComboPriceSource
import com.example.stock.core.domain.hedge.model.HedgeCombo
import com.example.stock.feature.hedge.common.HedgeFormat
import java.math.RoundingMode

/** 週檢視頁候選組合的文字（雜項 23） */
object HedgeComboText {

    /** 「加空 MTX 1 口、減空 SRF 2 口 → 29.33%」 */
    fun title(combo: HedgeCombo): String {
        val legs = combo.legs.joinToString("、") { leg ->
            if (leg.lotsChange > 0) "加空 ${leg.contractCode} ${leg.lotsChange} 口" else "減空 ${leg.contractCode} ${-leg.lotsChange} 口"
        }
        return "$legs → ${HedgeFormat.percent(combo.ratioAfter, decimals = 2)}"
    }

    /** 「總口數 4 口；加空需要原始保證金 52,000」 */
    fun detail(combo: HedgeCombo): String {
        val margin = when {
            combo.legs.none { it.lotsChange > 0 } -> "只減空，不需要保證金"
            combo.marginRequired == null -> "有契約還沒設定每口原始保證金，算不出需要的保證金"
            else -> "加空需要原始保證金 ${HedgeFormat.money(combo.marginRequired)}"
        }
        return "總口數 ${combo.totalLots} 口；$margin"
    }

    /** 「每口名目：MTX 1,100,000（近月 2026/12）、SRF 102,500（部位）」 */
    fun prices(contracts: List<ComboContract>): String =
        "每口名目：" + contracts.joinToString("、") { contract ->
            val perLot = HedgeFormat.money(contract.notionalPerLot.setScale(0, RoundingMode.HALF_UP).toLong())
            val month = contract.priceMonth?.let { HedgeFormat.contractMonth(it) }
            val source = when (contract.priceSource) {
                ComboPriceSource.POSITION -> "部位 $month"
                ComboPriceSource.NEAR_MONTH -> "近月 $month"
                ComboPriceSource.PROXY -> "現貨概估"
            }
            "${contract.contractCode} $perLot（$source）"
        }
}
