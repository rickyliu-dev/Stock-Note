package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.DividendFuturesImpact
import com.example.stock.core.domain.hedge.model.DividendReminder
import com.example.stock.core.domain.hedge.model.DividendReminderKind
import com.example.stock.core.domain.hedge.model.ExDividendEvent
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.SpotDividendRecord
import com.example.stock.core.domain.hedge.model.SpotHolding
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * 配息提醒（2026-12-15 Ricky：現貨配息提醒，和期貨空單除息扣款一起看）。純計算，不碰資料庫。
 *
 * - 快除息：除息日在今天到 [UPCOMING_DAYS] 天後，而且有持股（或有對應的股票期貨未平倉）。
 *   除息前一天收盤還持有才領得到；股票期貨空單會在除息當天被扣。
 * - 已除息：除息後 [RECORD_DAYS] 天內，還有持股、除息日之後沒記過這檔的現金股息，提醒發放後記帳；
 *   跨過除息日的股票期貨部位還沒填除息扣款的，也一起提醒。
 *
 * 只看新台幣帳戶的持股。代號比對時去掉 .TW、.TWO 這類後綴、忽略大小寫。
 */
object DividendReminderCalculator {

    const val UPCOMING_DAYS = 14
    const val RECORD_DAYS = 60

    fun reminders(
        events: List<ExDividendEvent>,
        holdings: List<SpotHolding>,
        dividendRecords: List<SpotDividendRecord>,
        positions: List<FuturesPosition>,
        specs: List<FuturesContractSpec>,
        dismissed: Set<String>,
        today: LocalDate
    ): List<DividendReminder> {
        val sharesByCode = holdings
            .filter { it.isHedgeCurrency }
            .groupBy { normalize(it.symbol) }
            .mapValues { (_, list) -> list.fold(BigDecimal.ZERO) { sum, h -> sum + h.shares } }
        val recordsByCode = dividendRecords.groupBy { normalize(it.symbol) }
        // 股票期貨：契約設定的概估現貨代號就是它的標的（SRF → 0050）；指數期貨沒有概估代號，不受除息影響
        val specsByUnderlying = specs
            .filter { it.proxySymbol != null }
            .groupBy { normalize(it.proxySymbol!!) }

        return events
            .distinctBy { normalize(it.code) to it.exDate }
            .mapNotNull { event ->
                val code = normalize(event.code)
                val shares = sharesByCode[code] ?: BigDecimal.ZERO
                val kind = when {
                    event.exDate >= today && event.exDate <= today.plus(DatePeriod(days = UPCOMING_DAYS)) ->
                        DividendReminderKind.UPCOMING
                    event.exDate < today && today <= event.exDate.plus(DatePeriod(days = RECORD_DAYS)) ->
                        DividendReminderKind.RECORD
                    else -> return@mapNotNull null
                }
                if (DividendReminder.keyOf(kind, code, event.exDate) in dismissed) return@mapNotNull null

                val futures = futuresImpacts(kind, event, specsByUnderlying[code].orEmpty(), positions)
                val needsCashRecord = kind == DividendReminderKind.UPCOMING ||
                    recordsByCode[code].orEmpty().none { it.date >= event.exDate }
                val hasSpot = shares.signum() > 0 && needsCashRecord
                if (!hasSpot && futures.isEmpty()) return@mapNotNull null

                DividendReminder(
                    kind = kind,
                    event = event.copy(code = code),
                    shares = if (hasSpot) shares else BigDecimal.ZERO,
                    estimatedCash = if (hasSpot) {
                        shares.multiply(event.cashDividend).setScale(0, RoundingMode.HALF_UP).toLong()
                    } else {
                        0L
                    },
                    futures = futures
                )
            }
            .sortedWith(compareBy({ it.event.exDate }, { it.event.code }))
    }

    /** 去掉 .TW、.TWO 這類後綴、轉大寫，現貨代號和預告表的代號才比得起來 */
    fun normalize(symbol: String): String = symbol.trim().substringBefore('.').uppercase()

    private fun futuresImpacts(
        kind: DividendReminderKind,
        event: ExDividendEvent,
        specs: List<FuturesContractSpec>,
        positions: List<FuturesPosition>
    ): List<DividendFuturesImpact> = specs.flatMap { spec ->
        positions
            .filter { it.contractCode == spec.code && it.openDate < event.exDate }
            .filter { position ->
                when (kind) {
                    // 快除息：現在還沒平倉的部位，到除息日還留著就會被扣
                    DividendReminderKind.UPCOMING -> position.isOpen
                    // 已除息：除息日當天還在（之後才平倉或還沒平倉），而且還沒填除息扣款
                    DividendReminderKind.RECORD ->
                        position.dividendAdjustment == 0L &&
                            (position.closeDate == null || position.closeDate >= event.exDate)
                }
            }
            .groupBy { it.side }
            .map { (side, list) ->
                val lots = list.sumOf { it.lots }
                DividendFuturesImpact(
                    contractCode = spec.code,
                    side = side,
                    lots = lots,
                    amount = FuturesPnlCalculator.dividendAdjustment(event.cashDividend, spec.multiplier, lots)
                )
            }
    }
}
