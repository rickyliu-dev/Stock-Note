package com.example.stock.feature.setting

import com.example.stock.core.domain.model.Account

/**
 * 清除走勢後詢問「要立即補回嗎？」用的估計值（卡 A3）。
 *
 * @param days 約略要補的天數（週一～週五估算，實際以交易日為準）
 * @param megabytes 約略下載量（2020 年以後每個交易日約 0.1 MB）
 */
data class AssetBackfillPrompt(
    val account: Account,
    val days: Int,
    val megabytes: Int
)
