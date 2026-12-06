package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.ClosePrefill
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.FuturesQuote
import kotlinx.datetime.LocalDate

/**
 * 已過結算日仍未平倉的期貨部位（雜項 21）。
 *
 * 結算日是預估（第三個星期三，不處理假日順延，架構 6.6）；結算日當天不算過期，隔天起才算。
 * 只用來提示，名目、比例、建議口數照樣計入這些部位（2026-12-06 決定：不排除、只提示）。
 */
object ExpiredPositionDetector {

    /** 未平倉、月份格式正確、而且預估結算日早於今天 */
    fun isExpired(position: FuturesPosition, today: LocalDate): Boolean =
        position.isOpen && isExpiredMonth(position.contractMonth, today)

    /** 契約月份的預估結算日早於今天；月份格式不對時不算過期 */
    fun isExpiredMonth(contractMonth: String, today: LocalDate): Boolean {
        val settlement = SettlementDateCalculator.settlementDate(contractMonth) ?: return false
        return settlement < today
    }

    fun expired(positions: List<FuturesPosition>, today: LocalDate): List<FuturesPosition> =
        positions.filter { isExpired(it, today) }

    /**
     * 平倉對話框的預設值：已過結算日的部位帶結算日與該月份最後一次抓到的期交所價格；
     * 其他部位帶今天、出場價空白。出場日不可以早於進場日。
     *
     * @param quote 這個部位「契約＋月份」最後一次抓到的期交所價格；沒有時為 null
     */
    fun closePrefill(position: FuturesPosition, today: LocalDate, quote: FuturesQuote?): ClosePrefill {
        val settlement = if (isExpired(position, today)) {
            SettlementDateCalculator.settlementDate(position.contractMonth)
        } else {
            null
        }
        val date = settlement ?: today
        return ClosePrefill(
            date = if (date < position.openDate) position.openDate else date,
            priceTimes100 = if (settlement != null) quote?.priceTimes100 else null,
            isExpired = settlement != null
        )
    }
}
