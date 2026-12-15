package com.example.stock.core.domain.dividend

import com.example.stock.core.domain.dividend.model.DividendHolding
import com.example.stock.core.domain.dividend.model.DividendRecord
import com.example.stock.core.domain.dividend.model.DividendReminderKind
import com.example.stock.core.domain.dividend.model.DividendReminderSettings
import com.example.stock.core.domain.dividend.model.ExDividendEvent
import com.example.stock.core.domain.dividend.model.SpotDividendReminder
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus

/**
 * 現貨配息提醒（2026-12-15，Basic、Pro 都有）。純計算，不碰資料庫。
 *
 * - 快除息：除息日在今天到 [UPCOMING_DAYS] 天後，而且有持股。除息前一天收盤還持有才領得到。
 * - 已除息：除息後 [RECORD_DAYS] 天內，還有持股、除息日之後沒記過這檔的現金股息，提醒發放後記帳。
 *
 * 設定裡關掉的種類不列；按過「不用再提醒」的不列。
 */
object SpotDividendReminderCalculator {

    const val UPCOMING_DAYS = 14
    const val RECORD_DAYS = 60

    fun reminders(
        events: List<ExDividendEvent>,
        holdings: List<DividendHolding>,
        dividendRecords: List<DividendRecord>,
        settings: DividendReminderSettings,
        dismissed: Set<String>,
        today: LocalDate
    ): List<SpotDividendReminder> {
        val sharesByCode = holdings
            .groupBy { DividendSymbols.normalize(it.symbol) }
            .mapValues { (_, list) -> list.fold(BigDecimal.ZERO) { sum, h -> sum + h.shares } }
        val recordsByCode = dividendRecords.groupBy { DividendSymbols.normalize(it.symbol) }

        return events
            .distinctBy { DividendSymbols.normalize(it.code) to it.exDate }
            .mapNotNull { event ->
                val code = DividendSymbols.normalize(event.code)
                val shares = sharesByCode[code] ?: return@mapNotNull null
                if (shares.signum() <= 0) return@mapNotNull null
                val kind = kindOf(event.exDate, today) ?: return@mapNotNull null
                if (!settings.showsSpot(kind)) return@mapNotNull null
                if (SpotDividendReminder.keyOf(kind, code, event.exDate) in dismissed) return@mapNotNull null
                if (kind == DividendReminderKind.RECORD &&
                    recordsByCode[code].orEmpty().any { it.date >= event.exDate }
                ) {
                    return@mapNotNull null
                }
                SpotDividendReminder(
                    kind = kind,
                    event = event.copy(code = code),
                    shares = shares,
                    estimatedCash = shares.multiply(event.cashDividend).setScale(0, RoundingMode.HALF_UP).toLong()
                )
            }
            .sortedWith(compareBy({ it.event.exDate }, { it.event.code }))
    }

    /** 除息日落在哪一種提醒；太早或太久以前回 null。期貨的除息提醒也用同一個時間窗 */
    fun kindOf(exDate: LocalDate, today: LocalDate): DividendReminderKind? = when {
        exDate >= today && exDate <= today.plus(DatePeriod(days = UPCOMING_DAYS)) -> DividendReminderKind.UPCOMING
        exDate < today && today <= exDate.plus(DatePeriod(days = RECORD_DAYS)) -> DividendReminderKind.RECORD
        else -> null
    }
}
