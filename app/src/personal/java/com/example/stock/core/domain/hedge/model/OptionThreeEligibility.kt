package com.example.stock.core.domain.hedge.model

import java.math.BigDecimal

/**
 * 選擇 3（平倉鎖利）是否開放（輔助 B）：每口名目 ÷ 避險基礎 ≤ 開放門檻（等於也開放）。
 *
 * @param notionalPerLot 每口名目（元）；算不出來（沒有現價、多種契約並存、沒有空單）時為 null
 * @param perLotRatio 每口佔避險基礎的比例（0.0958 代表 9.58%）；避險基礎為 0 或沒有每口名目時為 null
 * @param thresholdBp 目前規則的開放門檻
 */
data class OptionThreeEligibility(
    val isOpen: Boolean,
    val notionalPerLot: BigDecimal?,
    val perLotRatio: BigDecimal?,
    val thresholdBp: Long
)
