package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 平倉對話框的預設值（雜項 21），使用者可以直接修改。
 *
 * @param date 出場日：已過結算日的部位是預估結算日，其他是今天（不早於進場日）
 * @param priceTimes100 出場價 × 100：已過結算日的部位帶該月份最後一次抓到的期交所價格；沒有就是 null（空白）
 * @param isExpired 這筆部位已過結算日（對話框要說明預設值的來源）
 */
data class ClosePrefill(
    val date: LocalDate,
    val priceTimes100: Long?,
    val isExpired: Boolean
)
