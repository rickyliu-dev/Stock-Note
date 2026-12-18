package com.example.stock.feature.hedge.debt

import com.example.stock.core.domain.debt.PledgeAlertThresholds
import com.example.stock.feature.hedge.common.HedgeInputParser

/** 維持率提醒線對話框的兩個欄位轉成提醒線（整數 %）；不合理時丟 HedgeInputException（2026-12-18） */
internal fun parseThresholds(watchText: String, topUpText: String): PledgeAlertThresholds {
    val watch = HedgeInputParser.wholeNumber(watchText, "注意線")
    val topUp = HedgeInputParser.wholeNumber(topUpText, "補錢線")
    return PledgeAlertThresholds.validated(
        watch.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
        topUp.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    )
}
