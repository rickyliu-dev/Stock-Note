package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesSide

/**
 * 期貨部位「彙總」顯示的一列：同一個「契約＋月份＋多空」合成一列（雜項 28）。
 *
 * @param lots 口數加總
 * @param avgOpenPriceTimes100 進場價依口數加權平均（×100，四捨五入）
 * @param avgClosePriceTimes100 出場價依口數加權平均；只要有一筆沒有出場價就是 null
 * @param profit 損益加總；只要有一筆算不出來（契約設定被刪）就是 null
 * @param members 組成這一列的各筆部位（依原本順序）
 */
data class FuturesPositionGroup(
    val contractCode: String,
    val contractMonth: String,
    val side: FuturesSide,
    val lots: Long,
    val avgOpenPriceTimes100: Long,
    val avgClosePriceTimes100: Long?,
    val profit: Long?,
    val members: List<FuturesPositionValuation>
)

/** 期貨部位的彙總計算。純計算，不碰資料庫 */
object FuturesPositionGrouping {

    /** 依「契約＋月份＋多空」分組；分組順序照第一次出現的順序 */
    fun group(valuations: List<FuturesPositionValuation>): List<FuturesPositionGroup> =
        valuations
            .groupBy { Triple(it.position.contractCode, it.position.contractMonth, it.position.side) }
            .map { (key, members) ->
                val lots = members.sumOf { it.position.lots }
                val closePrices = members.map { it.position.closePriceTimes100 }
                FuturesPositionGroup(
                    contractCode = key.first,
                    contractMonth = key.second,
                    side = key.third,
                    lots = lots,
                    avgOpenPriceTimes100 = weightedAverage(members.map { it.position.openPriceTimes100 to it.position.lots }),
                    avgClosePriceTimes100 = if (closePrices.any { it == null }) {
                        null
                    } else {
                        weightedAverage(members.map { it.position.closePriceTimes100!! to it.position.lots })
                    },
                    profit = if (members.any { it.profit == null }) null else members.sumOf { it.profit!! },
                    members = members
                )
            }

    /**
     * 損益合計（頁面最下面那一列）。算不出來的部位不加進去，
     * 由 [hasUncomputable] 告訴畫面要提示。
     */
    fun totalProfit(valuations: List<FuturesPositionValuation>): Long =
        valuations.sumOf { it.profit ?: 0L }

    fun hasUncomputable(valuations: List<FuturesPositionValuation>): Boolean =
        valuations.any { it.profit == null }

    /** 依口數加權平均，四捨五入到整數（價格 ×100，所以等於四捨五入到小數第二位） */
    internal fun weightedAverage(pricesAndLots: List<Pair<Long, Long>>): Long {
        val totalLots = pricesAndLots.sumOf { it.second }
        if (totalLots <= 0L) return 0L
        val weighted = pricesAndLots.sumOf { (price, lots) -> price * lots }
        // 四捨五入（價格都是正數）
        return (weighted * 2 + totalLots) / (totalLots * 2)
    }
}
