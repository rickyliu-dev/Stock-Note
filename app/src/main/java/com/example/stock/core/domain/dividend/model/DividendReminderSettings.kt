package com.example.stock.core.domain.dividend.model

/**
 * 配息提醒的設定（2026-12-15 Ricky：可以整個關掉，也可以只看某幾種）。預設全部打開。
 *
 * @param enabled 總開關；關掉時所有配息提醒都不顯示，也不去抓除息預告
 * @param upcoming 快除息（現貨持股）
 * @param record 已除息、提醒記現金股息（現貨持股）
 * @param futures 期貨部位除息扣款（只有 Pro 的避險功能用得到；Basic 不顯示這個選項）
 */
data class DividendReminderSettings(
    val enabled: Boolean = true,
    val upcoming: Boolean = true,
    val record: Boolean = true,
    val futures: Boolean = true
) {
    /** 現貨的這種提醒要不要顯示 */
    fun showsSpot(kind: DividendReminderKind): Boolean = enabled && when (kind) {
        DividendReminderKind.UPCOMING -> upcoming
        DividendReminderKind.RECORD -> record
    }

    /** 期貨部位的除息扣款提醒要不要顯示 */
    val showsFutures: Boolean get() = enabled && futures

    /** 有沒有任何一種提醒會顯示；都沒有就不用抓除息預告 */
    fun showsAny(futuresAvailable: Boolean): Boolean =
        enabled && (upcoming || record || (futuresAvailable && futures))
}
