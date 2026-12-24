package com.example.stock.core.domain.debt

import com.example.stock.core.domain.hedge.model.HedgeInputException
import kotlinx.datetime.LocalDate

/** 存檔前檢查並整理一筆負債（2026-12-18）。不合法時丟 HedgeInputException，訊息直接顯示在對話框 */
object DebtValidator {

    const val MAX_RATE_PPM = 1_000_000L

    fun normalize(record: DebtRecord): DebtRecord {
        val name = record.name.trim()
        when (record.type) {
            // 質押的名稱就是公司名稱，存檔時由 SaveDebtRecordUseCase 帶入
            DebtType.PLEDGE -> if (record.pledgeCompanyId == null) throw HedgeInputException("請選質押公司")
            DebtType.LOAN -> if (name.isEmpty()) throw HedgeInputException("請填名稱")
        }
        when (record.type) {
            // 0 = 只補擔保品
            DebtType.PLEDGE -> if (record.principal < 0L) throw HedgeInputException("借款金額不能是負的")
            DebtType.LOAN -> if (record.principal <= 0L) throw HedgeInputException("本金要大於 0")
        }
        if (record.annualRatePpm !in 0L..MAX_RATE_PPM) throw HedgeInputException("年利率要在 0% 到 100% 之間")
        return when (record.type) {
            DebtType.PLEDGE -> {
                val symbol = record.pledgedSymbol?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
                val shares = record.pledgedShares
                if ((symbol == null) != (shares == null)) throw HedgeInputException("質押股票代號和股數要一起填（或都不填）")
                if (shares != null && shares <= 0L) throw HedgeInputException("質押股數要大於 0")
                if (record.isCollateralOnly && symbol == null) {
                    throw HedgeInputException("沒有借款時，質押股票代號和股數一定要填")
                }
                // 從來沒借過就沒有利率和利息；借過、還清的要留著，之前的利息才算得出來
                val neverBorrowed = record.isCollateralOnly && record.principalChanges.isEmpty()
                record.copy(
                    name = name,
                    annualRatePpm = if (neverBorrowed) 0L else record.annualRatePpm,
                    termMonths = null,
                    monthlyPayment = null,
                    pledgedSymbol = symbol,
                    pledgedShares = shares,
                    note = record.note.trim(),
                    rateChanges = if (neverBorrowed) emptyList() else normalizeRateChanges(record).map { it.copy(monthlyPayment = null) },
                    balanceCorrections = if (neverBorrowed) emptyList() else normalizeCorrections(record),
                    principalChanges = normalizePrincipalChanges(record),
                    interestMethod = InterestMethod.MONTHLY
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
                    pledgeCompanyId = null,
                    principalChanges = emptyList(),
                    note = record.note.trim(),
                    rateChanges = normalizeRateChanges(record),
                    balanceCorrections = normalizeCorrections(record)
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
            throw HedgeInputException("利率調整的生效日要在撥款日／借款日（$startDate）之後")
        }
        if (change.annualRatePpm !in 0L..MAX_RATE_PPM) throw HedgeInputException("新的年利率要在 0% 到 100% 之間")
        change.monthlyPayment?.let {
            if (it <= 0L) throw HedgeInputException("調整後的月付金要大於 0，不知道可以留空")
        }
    }

    /** 剩餘本金校正照日期排；不能同一天兩筆（2026-12-22） */
    private fun normalizeCorrections(record: DebtRecord): List<BalanceCorrection> {
        val sorted = record.balanceCorrections.sortedBy { it.date }
        sorted.forEach { checkCorrection(it, record.startDate) }
        sorted.zipWithNext().firstOrNull { (a, b) -> a.date == b.date }?.let { (a, _) ->
            throw HedgeInputException("${a.date} 有兩筆校正，刪掉一筆")
        }
        return sorted
    }

    /** 質押還款、再借照日期排，不能早於借款日 */
    private fun normalizePrincipalChanges(record: DebtRecord): List<PrincipalChange> {
        val sorted = record.principalChanges.sortedBy { it.date }
        sorted.firstOrNull()?.let {
            if (it.date < record.startDate) throw HedgeInputException("還款或再借的日期（${it.date}）不能早於借款日（${record.startDate}）")
        }
        return sorted
    }

    /** 檢查一筆校正；新增校正時對話框也先用這個檢查 */
    fun checkCorrection(correction: BalanceCorrection, startDate: LocalDate) {
        if (correction.date < startDate) throw HedgeInputException("校正的日期不能早於撥款日／借款日（$startDate）")
        if (correction.balance < 0L) throw HedgeInputException("金額不能是負的，繳完填 0")
    }
}
