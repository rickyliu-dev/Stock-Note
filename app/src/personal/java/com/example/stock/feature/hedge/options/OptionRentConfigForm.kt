package com.example.stock.feature.hedge.options

import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.feature.hedge.common.HedgeFormat
import kotlinx.serialization.Serializable

/** 收租參數對話框裡的文字欄位（卡 57），由 OptionRentViewModel.saveConfig 解析 */
@Serializable
data class OptionRentConfigForm(
    val pointValue: String,
    val distance: String,
    val lossShare: String,
    val multiple: String,
    val takeProfitSpend: String,
    val rentKeep: String,
    val rentBuyBack: String,
    val donationTarget: String,
    val strikeInterval: String,
    /** 捐款從哪一年開始；空白 = 今年 */
    val donationStartYear: String,
    /** 三種選擇權的每口手續費（元） */
    val feeWednesday: String,
    val feeFriday: String,
    val feeMonthly: String
) {
    companion object {
        fun from(config: OptionRentConfig) = OptionRentConfigForm(
            pointValue = config.pointValue.toString(),
            distance = HedgeFormat.bpNumber(config.strikeDistanceBp),
            lossShare = HedgeFormat.bpNumber(config.lossShareBp),
            multiple = HedgeFormat.priceInput(config.takeProfitMultipleTimes100),
            takeProfitSpend = HedgeFormat.bpNumber(config.takeProfitSpendBp),
            rentKeep = HedgeFormat.bpNumber(config.rentKeepBp),
            rentBuyBack = HedgeFormat.bpNumber(config.rentBuyBackBp),
            donationTarget = config.donationYearlyTarget.toString(),
            strikeInterval = config.strikeIntervalPoints.toString(),
            donationStartYear = config.donationStartYear?.toString().orEmpty(),
            feeWednesday = config.feeWednesday.toString(),
            feeFriday = config.feeFriday.toString(),
            feeMonthly = config.feeMonthly.toString()
        )
    }
}
