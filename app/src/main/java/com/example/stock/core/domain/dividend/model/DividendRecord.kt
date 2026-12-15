package com.example.stock.core.domain.dividend.model

import kotlinx.datetime.LocalDate

/** 核心記過的一筆現金股息（配息提醒用：除息日之後記過了就不再提醒「記股息」） */
data class DividendRecord(
    val symbol: String,
    val date: LocalDate
)
