package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionExpiryKind
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/**
 * 從結算日看是哪一種選擇權（2026-12-30）：第三個週三是月選，其他週三是週三選，週五是週五選。
 * 放假順延會讓日期對不上（例如 2027/1/1 週五放假，那組改在 1/4 週一結算，仍是週五選），
 * 所以其他天回 null，讓使用者自己選；看得出來的也可以手動改。
 */
object OptionExpiryKindResolver {

    fun resolve(expiryDate: LocalDate): OptionExpiryKind? = when (expiryDate.dayOfWeek) {
        DayOfWeek.WEDNESDAY -> if (isThirdWednesday(expiryDate)) OptionExpiryKind.MONTHLY else OptionExpiryKind.WEDNESDAY
        DayOfWeek.FRIDAY -> OptionExpiryKind.FRIDAY
        else -> null
    }

    private fun isThirdWednesday(date: LocalDate): Boolean {
        val contractMonth = "%04d%02d".format(date.year, date.month.number)
        return SettlementDateCalculator.settlementDate(contractMonth) == date
    }
}
