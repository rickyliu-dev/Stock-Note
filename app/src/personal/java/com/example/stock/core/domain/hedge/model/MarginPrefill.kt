package com.example.stock.core.domain.hedge.model

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/** 記錄出入金後「同時更新維持率紀錄？」的預設值（卡 56 已確認 7） */
@Serializable
data class MarginPrefill(
    val date: LocalDate,
    val equity: Long,
    val originalMarginTotal: Long
)
