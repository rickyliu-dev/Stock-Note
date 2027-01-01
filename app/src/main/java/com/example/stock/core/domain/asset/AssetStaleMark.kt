package com.example.stock.core.domain.asset

import kotlinx.datetime.LocalDate

/**
 * 一個帳戶的走勢過期記號（2027-01-01 改）：除了從哪天起過期，還記得最近一次改動的當天，走勢點重寫過沒有。
 * 當天記、當天的點也重寫過的交易不用提醒；沒重寫到（App 先關掉、不是首頁目前的帳戶）就留著，隔天提醒。
 */
data class AssetStaleMark(
    /** 走勢從這天起過期 */
    val from: LocalDate,
    /** 最近一次改動，改動當天的點還沒重寫；null 代表重寫過了，或是更新前留下的舊記號 */
    val pendingChange: PendingChange? = null
) {

    /** @property id 每次改動都不同，用來確認寫點的期間沒有再改過 */
    data class PendingChange(val date: LocalDate, val id: String)

    /** 用包含 [changeId] 這次改動的交易，寫好了 [date]（今天）的點；回傳 null 代表不用再提醒 */
    fun afterRecorded(date: LocalDate, changeId: String?): AssetStaleMark? = when {
        // 寫點的時候又改了：等下一次重寫
        pendingChange?.id != changeId -> this
        // 今天以前的點都沒受影響，今天的點已經是新的
        from >= date -> null
        else -> copy(pendingChange = null)
    }

    /** [clearedFrom] 到昨天的點已經清掉等著補回；回傳 null 代表不用再提醒 */
    fun afterRecompute(clearedFrom: LocalDate, today: LocalDate): AssetStaleMark? = when {
        // 清的時候又改到更早的交易，那段還沒清到
        from < clearedFrom -> this
        // 重算不碰今天的點，今天的改動還沒寫進去就繼續等
        pendingChange?.date == today -> copy(from = today)
        else -> null
    }

    companion object {
        /** 又有交易改動：過期日期保留最早的，改動換成這一次 */
        fun afterChange(current: AssetStaleMark?, from: LocalDate, change: PendingChange): AssetStaleMark =
            AssetStaleMark(from = minOf(current?.from ?: from, from), pendingChange = change)
    }
}
