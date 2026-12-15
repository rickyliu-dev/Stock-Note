package com.example.stock.core.domain.dividend.model

/** 配息提醒的時間點（2026-12-15） */
enum class DividendReminderKind {
    /** 快除息：除息日在今天到之後幾天內 */
    UPCOMING,

    /** 已除息：記得在發放後記現金股息；期貨部位還沒填除息扣款也提醒 */
    RECORD
}
