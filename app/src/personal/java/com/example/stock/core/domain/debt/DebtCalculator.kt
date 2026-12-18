package com.example.stock.core.domain.debt

import kotlin.math.pow
import kotlin.math.roundToLong
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.plus

/**
 * 質押和貸款的純計算（2026-12-18）。
 *
 * - 質押：借款金額不變，每月利息 = 借款 × 年利率 ÷ 12。
 * - 貸款：撥款日之後每月同一天繳一期。每期利息 = 剩餘本金 × 年利率 ÷ 12（四捨五入到元），
 *   月付金扣掉利息的部分拿去還本金。有期數時繳完最後一期就是 0（吸收四捨五入的差）。
 *   月付金沒填時用本息平均攤還算：本金 × r ÷ (1 − (1 + r)^−期數)，r = 年利率 ÷ 12。
 *   沒有期數、也沒填月付金時（例如向親友借、沒約定怎麼還），剩餘就是本金。
 */
object DebtCalculator {

    /** 沒有期數時最多算 100 年，避免月付金小於利息時一直算下去 */
    const val MAX_PERIODS = 1200

    private fun monthlyRate(annualRateBp: Long): Double = annualRateBp / 10_000.0 / 12.0

    /** 本息平均攤還的月付金（元，四捨五入）；利率 0 時是本金 ÷ 期數 */
    fun amortizedPayment(principal: Long, annualRateBp: Long, termMonths: Int): Long {
        require(termMonths > 0) { "termMonths must be > 0" }
        val r = monthlyRate(annualRateBp)
        val payment = if (r == 0.0) {
            principal.toDouble() / termMonths
        } else {
            principal * r / (1 - (1 + r).pow(-termMonths))
        }
        return payment.roundToLong()
    }

    /** 貸款每月要繳多少：自己填的優先，其次用期數算；都沒有時 null。質押是 null（看 monthlyInterest） */
    fun monthlyPayment(record: DebtRecord): Long? = when (record.type) {
        DebtType.PLEDGE -> null
        DebtType.LOAN -> record.monthlyPayment
            ?: record.termMonths?.let { amortizedPayment(record.principal, record.annualRateBp, it) }
    }

    /** 質押每月利息（元，四捨五入） */
    fun pledgeMonthlyInterest(record: DebtRecord): Long =
        (record.principal * monthlyRate(record.annualRateBp)).roundToLong()

    /** 第 k 期的繳款日（k 從 1 開始） */
    fun dueDate(record: DebtRecord, k: Int): LocalDate = record.startDate.plus(DatePeriod(months = k))

    /** 到 date（含）為止已經到期幾期；撥款日之前是 0；有期數時最多到期數 */
    fun paymentsMade(record: DebtRecord, date: LocalDate): Int {
        if (date < record.startDate) return 0
        val limit = record.termMonths ?: MAX_PERIODS
        // monthsUntil 遇到月底時可能差一，用實際的繳款日校正
        var k = record.startDate.monthsUntil(date).coerceIn(0, limit)
        while (k > 0 && dueDate(record, k) > date) k--
        while (k < limit && dueDate(record, k + 1) <= date) k++
        return k
    }

    /** date 那天還欠多少（元）；借款日之前是 0 */
    fun remainingBalance(record: DebtRecord, date: LocalDate): Long {
        if (date < record.startDate) return 0L
        if (record.type == DebtType.PLEDGE) return record.principal
        val payment = monthlyPayment(record) ?: return record.principal
        val made = paymentsMade(record, date)
        val term = record.termMonths
        if (term != null && made >= term) return 0L
        return balanceAfter(record.principal, record.annualRateBp, payment, made)
    }

    private fun balanceAfter(principal: Long, annualRateBp: Long, payment: Long, periods: Int): Long {
        val r = monthlyRate(annualRateBp)
        var balance = principal
        repeat(periods) {
            val interest = (balance * r).roundToLong()
            balance = balance + interest - payment
            if (balance <= 0L) return 0L
        }
        return balance
    }

    /**
     * 預計還清日（最後一期的繳款日）。
     * 有期數：撥款日＋期數個月。沒期數但有月付金：一期一期算到 0；月付金不夠付利息時 null。質押是 null。
     */
    fun payoffDate(record: DebtRecord): LocalDate? {
        if (record.type == DebtType.PLEDGE) return null
        record.termMonths?.let { return dueDate(record, it) }
        val payment = record.monthlyPayment ?: return null
        val r = monthlyRate(record.annualRateBp)
        var balance = record.principal
        for (k in 1..MAX_PERIODS) {
            val interest = (balance * r).roundToLong()
            balance = balance + interest - payment
            if (balance <= 0L) return dueDate(record, k)
        }
        return null
    }

    /** 全部負債在 date 那天的合計 */
    fun totalDebt(records: List<DebtRecord>, date: LocalDate): Long =
        records.sumOf { remainingBalance(it, date) }

    /** 這個月要付多少：還沒還清的貸款月付金＋質押利息；還沒開始的不算 */
    fun monthlyOutflow(records: List<DebtRecord>, date: LocalDate): Long =
        records.filter { remainingBalance(it, date) > 0L }.sumOf { record ->
            when (record.type) {
                DebtType.PLEDGE -> pledgeMonthlyInterest(record)
                DebtType.LOAN -> monthlyPayment(record) ?: 0L
            }
        }

    /**
     * 質押維持率（%）= 質押股數 × 現價 ÷ 借款 × 100。沒填股票、沒有報價或借款是 0 時 null。
     * 券商的實際算法和追繳線以券商為準，這裡只是參考。
     */
    fun pledgeMaintenancePercent(record: DebtRecord, price: Double?): Double? {
        if (record.type != DebtType.PLEDGE) return null
        val shares = record.pledgedShares ?: return null
        if (price == null || record.principal <= 0L) return null
        return shares * price / record.principal * 100.0
    }
}
