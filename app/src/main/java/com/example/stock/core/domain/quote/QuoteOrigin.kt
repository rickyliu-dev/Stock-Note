package com.example.stock.core.domain.quote

import kotlinx.datetime.LocalDate

/**
 * 一檔報價的來源與時間，給畫面標示。
 *
 * @param price 這個來源給的價格；畫面上的價格不是它時，標示就不適用
 * @param date 資料的日期；備援與保留的價格不知道日期，是 null
 * @param time 資料的時間（HH:mm:ss）；收盤、備援沒有
 * @param isTrial 目前在試撮
 */
data class QuoteOrigin(
    val price: Double,
    val source: QuoteSource,
    val date: LocalDate? = null,
    val time: String? = null,
    val isTrial: Boolean = false
)
