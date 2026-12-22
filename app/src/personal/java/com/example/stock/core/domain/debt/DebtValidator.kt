package com.example.stock.core.domain.debt

import com.example.stock.core.domain.hedge.model.HedgeInputException
import kotlinx.datetime.LocalDate

/** 存檔前檢查並整理一筆負債（2026-12-18）。不合法時丟 HedgeInputException，訊息直接顯示在對話框 */
object DebtValidator {

    const val MAX_RATE_PPM = 1_000_000L

    fun normalize(record: DebtRecord): DebtRecord {
        val name = record.name.trim()
        if (name.isEmpty()) throw HedgeInputException("請填名稱")
        if (record.principal <= 0L) {
            throw HedgeInputException(if (record.type == DebtType.PLEDGE) "借款金額要大於 0" else "本金要大於 0")
        }
        if (record.annualRatePpm !in 0L..MAX_RATE_PPM) throw HedgeInputException("年利率要在 0% 到 100% 之間")
        return when (record.type) {
            DebtType.PLEDGE -> {
                val symbol = record.pledgedSymbol?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
                val shares = record.pledgedShares
                if ((symbol == null) != (shares == null)) throw HedgeInputException("質押股票代號和股數要一起填（或都不填）")
                if (shares != null && shares <= 0L) throw HedgeInputException("質押股數要大於 0")
                record.copy(
                    name = name,
                    termMonths = null,
                    monthlyPayment = null,
                    pledgedSymbol = symbol,
                    pledgedShares = shares,
                    note = record.note.trim(),
                    rateChanges = emptyList()
                )
            }
            DebtType.LOAN -> {
                record.termMonths?.let {
                    if (it !in 1..DebtCalculator.MAX_PERIODS) throw HedgeInputException("期數要是 1 到 ${DebtCalculator.MAX_PERIODS} 個月")
                }
                record.monthlyPayment?.let {
                    if (it <= 0L) throw HedgeInputException("月付金要大於 0，不知道可以留空")
                }
                record.copy(
                    name = name,
                    pledgedSymbol = null,
                    pledgedShares = null,
                    note = record.note.trim(),
                    rateChanges = normalizeRateChanges(record)
                )
            }
        }
    }

    /** 利率調整照生效日排好；生效日要在撥款日之後、不能同一天兩筆（2026-12-20） */
    private fun normalizeRateChanges(record: DebtRecord): List<RateChange> {
        val sorted = record.rateChanges.sortedBy { it.effectiveDate }
        sorted.forEach { checkRateChange(it, record.startDate) }
        sorted.zipWithNext().firstOrNull { (a, b) -> a.effectiveDate == b.effectiveDate }?.let { (a, _) ->
            throw HedgeInputException("${a.effectiveDate} 有兩筆利率調整，刪掉一筆")
        }
        return sorted
    }

    /** 檢查一筆利率調整；新增調整時對話框也先用這個檢查 */
    fun checkRateChange(change: RateChange, startDate: LocalDate) {
        if (change.effectiveDate <= startDate) {
            throw HedgeInputException("利率調整的生效日要在撥款日（$startDate）之後")
        }
        if (change.annualRatePpm !in 0L..MAX_RATE_PPM) throw HedgeInputException("新的年利率要在 0% 到 100% 之間")
        change.monthlyPayment?.let {
            if (it <= 0L) throw HedgeInputException("調整後的月付金要大於 0，不知道可以留空")
        }
    }
}
