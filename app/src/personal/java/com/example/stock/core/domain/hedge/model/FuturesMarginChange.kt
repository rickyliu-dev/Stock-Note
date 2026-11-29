package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/** 一個契約的原始保證金被期交所公告值更新（卡 30），提示訊息用 */
data class FuturesMarginChange(
    val contractCode: String,
    val before: Long,
    val after: Long,
    val date: LocalDate
)
