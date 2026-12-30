package com.example.stock.core.domain.hedge.model

/**
 * 選擇權的種類（2026-12-30）：期貨商的每口手續費照種類不同，所以每組收租要記是哪一種。
 *
 * @param label 畫面上的名稱
 */
enum class OptionExpiryKind(val label: String) {
    /** 週三結算的週選（第三個週三以外） */
    WEDNESDAY("週三選"),

    /** 週五結算的週選 */
    FRIDAY("週五選"),

    /** 第三個週三結算的月選 */
    MONTHLY("月選")
}
