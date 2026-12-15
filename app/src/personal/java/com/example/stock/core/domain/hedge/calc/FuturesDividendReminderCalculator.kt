package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.dividend.DividendSymbols
import com.example.stock.core.domain.dividend.SpotDividendReminderCalculator
import com.example.stock.core.domain.dividend.model.DividendReminderKind
import com.example.stock.core.domain.dividend.model.DividendReminderSettings
import com.example.stock.core.domain.dividend.model.ExDividendEvent
import com.example.stock.core.domain.hedge.model.DividendFuturesImpact
import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.FuturesDividendReminder
import com.example.stock.core.domain.hedge.model.FuturesPosition
import kotlinx.datetime.LocalDate

/**
 * 期貨部位的除息提醒（2026-12-15，只有 Pro）。純計算，不碰資料庫。
 * 時間窗和現貨的配息提醒相同（[SpotDividendReminderCalculator.kindOf]）：
 *
 * - 快除息：還沒平倉的股票期貨部位，到除息日還留著，空單權益數會被扣、多單會加。
 * - 已除息：除息日當天還在的部位，還沒填除息扣款的，提醒去填。
 *
 * 股票期貨的標的就是契約設定的概估現貨代號（SRF → 0050）；指數期貨沒有概估代號，不受除息影響。
 * 設定裡關掉「期貨部位除息扣款」或總開關時不列。
 */
object FuturesDividendReminderCalculator {

    fun reminders(
        events: List<ExDividendEvent>,
        positions: List<FuturesPosition>,
        specs: List<FuturesContractSpec>,
        settings: DividendReminderSettings,
        dismissed: Set<String>,
        today: LocalDate
    ): List<FuturesDividendReminder> {
        if (!settings.showsFutures) return emptyList()
        val specsByUnderlying = specs
            .filter { it.proxySymbol != null }
            .groupBy { DividendSymbols.normalize(it.proxySymbol!!) }
        if (specsByUnderlying.isEmpty()) return emptyList()

        return events
            .distinctBy { DividendSymbols.normalize(it.code) to it.exDate }
            .mapNotNull { event ->
                val code = DividendSymbols.normalize(event.code)
                val underlyingSpecs = specsByUnderlying[code] ?: return@mapNotNull null
                val kind = SpotDividendReminderCalculator.kindOf(event.exDate, today) ?: return@mapNotNull null
                if (FuturesDividendReminder.keyOf(kind, code, event.exDate) in dismissed) return@mapNotNull null
                val futures = futuresImpacts(kind, event, underlyingSpecs, positions)
                if (futures.isEmpty()) return@mapNotNull null
                FuturesDividendReminder(kind = kind, event = event.copy(code = code), futures = futures)
            }
            .sortedWith(compareBy({ it.event.exDate }, { it.event.code }))
    }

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
