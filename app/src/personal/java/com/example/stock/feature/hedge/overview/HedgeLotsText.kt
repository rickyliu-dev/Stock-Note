package com.example.stock.feature.hedge.overview

import com.example.stock.core.domain.hedge.model.ContractLots
import com.example.stock.core.domain.hedge.model.HedgeOverview
import com.example.stock.core.domain.hedge.model.TargetLots
import com.example.stock.feature.hedge.common.HedgeFormat

/** 週檢視頁口數相關的文字（雜項 20：口數只在同契約內相減，別的契約的多單另外列出） */
object HedgeLotsText {

    /** 「3 口（SRF）」；有別的契約的多單時標明是哪個契約的口數，沒有就和以前一樣只寫口數 */
    fun netShortLots(overview: HedgeOverview): String {
        val code = overview.referenceContractCode
        return if (overview.unmatchedLongs.isNotEmpty() && code != null) {
            "${overview.netShortLots} 口（$code）"
        } else {
            "${overview.netShortLots} 口"
        }
    }

    /** 「SRF 3 口（名目 307,500，已算進淨空單名目）」 */
    fun unmatchedLong(long: ContractLots): String =
        "${long.contractCode} ${long.lots} 口（名目 ${HedgeFormat.money(long.notional)}，已算進淨空單名目）"

    /** 「建議口數 SRF 5 口（加空 2 口），調整後 27.34%」；不知道參考契約時不寫契約代碼 */
    fun suggestion(target: TargetLots, referenceContractCode: String?): String {
        val diffText = when {
            target.lotsDiff > 0 -> "加空 ${target.lotsDiff} 口"
            target.lotsDiff < 0 -> "減空 ${-target.lotsDiff} 口"
            else -> "口數不變"
        }
        val lots = if (referenceContractCode != null) "$referenceContractCode ${target.targetLots}" else "${target.targetLots}"
        return "建議口數 $lots 口（$diffText），調整後 ${HedgeFormat.percent(target.ratioAfter, decimals = 2)}"
    }
}
