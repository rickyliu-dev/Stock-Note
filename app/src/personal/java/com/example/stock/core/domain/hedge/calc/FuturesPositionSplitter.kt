package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesCloseSplit
import com.example.stock.core.domain.hedge.model.FuturesPosition
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.datetime.LocalDate

/**
 * 平倉時把一列部位拆成「已平倉的口數」與「剩下的口數」（避險功能架構 5.4）。
 * 只負責算出兩列的內容；輸入是否合法由 FuturesPositionValidator 檢查，寫入資料庫由 Repository 處理。
 */
object FuturesPositionSplitter {

    /**
     * 進場手續費稅依口數比例分攤：已平倉那列四捨五入到元，餘數留在剩下那列。
     * 全部平倉（closeLots == 口數）時不拆列。
     */
    fun close(
        position: FuturesPosition,
        closeLots: Long,
        closeDate: LocalDate,
        closePriceTimes100: Long,
        closeFeeAndTax: Long
    ): FuturesCloseSplit {
        if (closeLots >= position.lots) {
            return FuturesCloseSplit(
                closed = position.copy(
                    closeDate = closeDate,
                    closePriceTimes100 = closePriceTimes100,
                    closeFeeAndTax = closeFeeAndTax
                ),
                remaining = null
            )
        }

        val closedOpenFee = BigDecimal(position.openFeeAndTax)
            .multiply(BigDecimal(closeLots))
            .divide(BigDecimal(position.lots), 0, RoundingMode.HALF_UP)
            .toLong()

        return FuturesCloseSplit(
            closed = position.copy(
                lots = closeLots,
                openFeeAndTax = closedOpenFee,
                closeDate = closeDate,
                closePriceTimes100 = closePriceTimes100,
                closeFeeAndTax = closeFeeAndTax
            ),
            remaining = position.copy(
                id = 0L,
                lots = position.lots - closeLots,
                openFeeAndTax = position.openFeeAndTax - closedOpenFee
            )
        )
    }
}
