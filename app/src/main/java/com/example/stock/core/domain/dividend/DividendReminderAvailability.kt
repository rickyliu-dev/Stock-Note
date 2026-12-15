package com.example.stock.core.domain.dividend

/**
 * 各版本有哪些配息提醒（2026-12-15）。現貨的快除息、記股息 Basic 和 Pro 都有；
 * 期貨部位除息扣款只有 Pro（有避險功能）才有。由各 flavor 的 DividendReminderAvailabilityModule 綁定。
 */
interface DividendReminderAvailability {
    val futuresReminder: Boolean
}
