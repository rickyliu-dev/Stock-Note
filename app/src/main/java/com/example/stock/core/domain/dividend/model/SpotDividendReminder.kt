package com.example.stock.core.domain.dividend.model

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/**
 * 一則現貨配息提醒（Basic、Pro 都有）。
 *
 * @param shares 新台幣帳戶的持股加總（股）
 * @param estimatedCash 預估領到的現金股息（元）= 持股 × 每股配息，四捨五入
 */
data class SpotDividendReminder(
    val kind: DividendReminderKind,
    val event: ExDividendEvent,
    val shares: BigDecimal,
    val estimatedCash: Long
) {
    /** 按「不用再提醒」時記下的 key */
    val key: String get() = keyOf(kind, event.code, event.exDate)

    companion object {
        /** 例如 UPCOMING:0050:2026-12-18；最後一段是除息日，清舊 key 時用 */
        fun keyOf(kind: DividendReminderKind, code: String, exDate: LocalDate): String = "${kind.name}:$code:$exDate"
    }
}
