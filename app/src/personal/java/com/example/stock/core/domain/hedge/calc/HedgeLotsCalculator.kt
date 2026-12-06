package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.ContractLots
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.FuturesSide
import java.math.BigDecimal

/**
 * 口數的定義（雜項 20，避險功能架構 6.4）：
 * - 口數只在「同一個契約」內相減（不分月份）：Σ 各契約 max(0, 空單口數 − 同契約多單口數)。
 *   只有一種契約的空單時，就是參考契約的淨空單口數 n。
 * - 別的契約的多單（例如空小台、多 SRF 鎖利）不減口數，另外列出；它的名目照樣算進淨空單名目。
 */
object HedgeLotsCalculator {

    /** @param computable 契約設定找得到的未平倉部位估值 */
    fun netShortLots(computable: List<FuturesPositionValuation>): Long =
        computable.groupBy { it.position.contractCode }.values.sumOf { positions ->
            maxOf(0L, lotsOf(positions, FuturesSide.SHORT) - lotsOf(positions, FuturesSide.LONG))
        }

    /**
     * 沒有同契約空單可以抵銷的多單，依契約列出（依契約代碼排序）。
     * 同契約的多單如果比空單多，多出來的部分也列在這裡。
     */
    fun unmatchedLongs(computable: List<FuturesPositionValuation>): List<ContractLots> =
        computable.groupBy { it.position.contractCode }
            .mapNotNull { (code, positions) ->
                val shortLots = lotsOf(positions, FuturesSide.SHORT)
                val longs = positions.filter { it.position.side == FuturesSide.LONG }
                val longLots = longs.sumOf { it.position.lots }
                val unmatched = longLots - shortLots
                if (unmatched <= 0L) return@mapNotNull null
                // 名目依多出來的口數比例分攤（多單只有一個月份時就是全部的多單名目）
                val longNotional = longs.sumOf { it.notional ?: 0L }
                ContractLots(
                    contractCode = code,
                    lots = unmatched,
                    notional = if (unmatched == longLots) longNotional else longNotional * unmatched / longLots
                )
            }
            .sortedBy { it.contractCode }

    /**
     * 其他淨名目 O = 目前淨空單名目（空 − 多，不截斷成 0）− 口數 × 每口名目。
     * 也就是參考契約那幾口以外的部位貢獻的名目；別的契約的多單會讓它變成負數。
     */
    fun otherNetNotional(grossShort: Long, grossLong: Long, lots: Long, notionalPerLot: BigDecimal): BigDecimal =
        BigDecimal(grossShort - grossLong).subtract(notionalPerLot.multiply(BigDecimal(lots)))

    private fun lotsOf(positions: List<FuturesPositionValuation>, side: FuturesSide): Long =
        positions.filter { it.position.side == side }.sumOf { it.position.lots }
}
