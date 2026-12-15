package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.HedgeInputException
import kotlinx.datetime.LocalDate

/**
 * 期貨部位的輸入驗證。不合法時丟出 HedgeInputException，訊息可直接顯示。
 */
object FuturesPositionValidator {

    /** 新增／修改部位時的檢查：口數 > 0、價格 > 0、月份是 yyyyMM；已平倉的部位連出場資料一起檢查 */
    fun validate(position: FuturesPosition) {
        if (position.contractCode.isBlank()) throw HedgeInputException("請選擇契約")
        if (!SettlementDateCalculator.isValidContractMonth(position.contractMonth)) {
            throw HedgeInputException("契約月份格式要是 yyyyMM，例如 202612")
        }
        if (position.lots <= 0L) throw HedgeInputException("口數要大於 0")
        if (position.openPriceTimes100 <= 0L) throw HedgeInputException("進場價要大於 0")
        if (position.openFeeAndTax < 0L) throw HedgeInputException("進場手續費稅不可以是負數")
        if (position.dividendAdjustment < 0L) throw HedgeInputException("除息扣款不可以是負數")

        val closeDate = position.closeDate
        val closePrice = position.closePriceTimes100
        if (closeDate != null || closePrice != null) {
            if (closeDate == null || closePrice == null) throw HedgeInputException("出場日與出場價要一起填")
            validateClose(position, position.lots, closeDate, closePrice, position.closeFeeAndTax ?: 0L)
        }
    }

    /** 平倉時的檢查：平倉口數 ≤ 未平倉口數、出場價 > 0、出場日不早於進場日 */
    fun validateClose(
        position: FuturesPosition,
        closeLots: Long,
        closeDate: LocalDate,
        closePriceTimes100: Long,
        closeFeeAndTax: Long
    ) {
        if (closeLots <= 0L) throw HedgeInputException("平倉口數要大於 0")
        if (closeLots > position.lots) throw HedgeInputException("平倉口數不可以超過未平倉口數（${position.lots} 口）")
        if (closePriceTimes100 <= 0L) throw HedgeInputException("出場價要大於 0")
        if (closeFeeAndTax < 0L) throw HedgeInputException("出場手續費稅不可以是負數")
        if (closeDate < position.openDate) throw HedgeInputException("出場日不可以早於進場日")
    }
}
