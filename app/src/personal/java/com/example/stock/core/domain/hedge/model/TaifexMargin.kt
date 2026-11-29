package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate

/**
 * 期交所保證金一覽表的一列（卡 30）。
 *
 * @param contract 股票期貨是契約代碼（SRF）；指數期貨是中文名稱（臺股期貨），由 TaifexIndexFuturesNames 對應
 * @param initialMargin 原始保證金（元）
 * @param date 公告的資料日期
 */
data class TaifexMargin(
    val contract: String,
    val initialMargin: Long,
    val date: LocalDate
)
