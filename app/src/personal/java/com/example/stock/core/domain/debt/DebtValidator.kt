package com.example.stock.core.domain.debt

import com.example.stock.core.domain.hedge.model.HedgeInputException

/** 存檔前檢查並整理一筆負債（2026-12-18）。不合法時丟 HedgeInputException，訊息直接顯示在對話框 */
object DebtValidator {

    const val MAX_RATE_BP = 10_000L

    fun normalize(record: DebtRecord): DebtRecord {
        val name = record.name.trim()
        if (name.isEmpty()) throw HedgeInputException("請填名稱")
        if (record.principal <= 0L) {
            throw HedgeInputException(if (record.type == DebtType.PLEDGE) "借款金額要大於 0" else "本金要大於 0")
        }
        if (record.annualRateBp !in 0L..MAX_RATE_BP) throw HedgeInputException("年利率要在 0% 到 100% 之間")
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
                    note = record.note.trim()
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
                    note = record.note.trim()
                )
            }
        }
    }
}
