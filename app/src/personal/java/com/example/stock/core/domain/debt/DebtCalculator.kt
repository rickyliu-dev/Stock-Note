package com.example.stock.core.domain.debt

import kotlin.math.pow
import kotlin.math.roundToLong
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil
import kotlinx.datetime.monthsUntil
import kotlinx.datetime.plus

/**
 * 質押和貸款的純計算（2026-12-18）。
 *
 * - 質押：每日計息，見 [PledgeCalculator]；每月利息只是估計，= 借款 × 現在的年利率 ÷ 12。
 * - 貸款：撥款日之後每月同一天繳一期。每期利息 = 剩餘本金 × 年利率 ÷ 12（四捨五入到元），
 *   月付金扣掉利息的部分拿去還本金。有期數時繳完最後一期就是 0（吸收四捨五入的差）。
 *   利率調整（2026-12-20）見 [RateChange]：從生效日之後的那一期改用新利率，月付金跟著重算或用填的。
 *   利息算法（2026-12-22）見 [InterestMethod]：每月固定或照實際天數；期數算的月付金都用每月固定的公式。
 *   月付金沒填時用本息平均攤還算：本金 × r ÷ (1 − (1 + r)^−期數)，r = 年利率 ÷ 12。
 *   沒有期數、也沒填月付金時（例如向親友借、沒約定怎麼還），剩餘就是本金。
 */
object DebtCalculator {

    /** 沒有期數時最多算 100 年，避免月付金小於利息時一直算下去 */
    const val MAX_PERIODS = 1200

    private fun monthlyRate(annualRatePpm: Long): Double = annualRatePpm / 1_000_000.0 / 12.0

    /** 本息平均攤還的月付金（元，四捨五入）；利率 0 時是本金 ÷ 期數 */
    fun amortizedPayment(principal: Long, annualRatePpm: Long, termMonths: Int): Long {
        require(termMonths > 0) { "termMonths must be > 0" }
        val r = monthlyRate(annualRatePpm)
        val payment = if (r == 0.0) {
            principal.toDouble() / termMonths
        } else {
            principal * r / (1 - (1 + r).pow(-termMonths))
        }
        return payment.roundToLong()
    }

    /** 貸款撥款時每月要繳多少：自己填的優先，其次用期數算；都沒有時 null。質押是 null（看 monthlyInterest） */
    fun monthlyPayment(record: DebtRecord): Long? = when (record.type) {
        DebtType.PLEDGE -> null
        DebtType.LOAN -> record.monthlyPayment
            ?: record.termMonths?.let { amortizedPayment(record.principal, record.annualRatePpm, it) }
    }

    /** 質押每月利息（元，四捨五入），照 date 那天的借款和年利率估 */
    fun pledgeMonthlyInterest(record: DebtRecord, date: LocalDate): Long =
        (PledgeCalculator.principalOn(record, maxOf(date, record.startDate)) *
            monthlyRate(PledgeCalculator.rateOn(record, date))).roundToLong()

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

    /**
     * 貸款到 date 那天的狀態（2026-12-20，含利率調整；12-22 含剩餘本金校正，date 以後的校正不算）：
     * 已繳幾期、剩多少、下一期用的利率和月付金。
     * 提早還清時已繳期數停在還清那一期。質押請用 [remainingBalance]、[pledgeMonthlyInterest]。
     */
    fun loanStatus(record: DebtRecord, date: LocalDate): LoanStatus {
        val walker = LoanWalker(record, asOf = date)
        val due = paymentsMade(record, date)
        while (walker.period < due && !walker.paidOff) walker.payNext()
        if (!walker.paidOff && walker.hasNextPeriod) walker.applyChangesForNextPeriod()
        return LoanStatus(
            paymentsMade = walker.period,
            balance = walker.balance,
            annualRatePpm = walker.ratePpm,
            payment = walker.payment,
            paymentIsComputed = walker.paymentIsComputed,
            lastRateChange = walker.lastChange,
            lastCorrection = walker.lastCorrection
        )
    }

    /** date 那天還欠多少（元）；借款日之前是 0。質押含累計的未付利息（2026-12-24） */
    fun remainingBalance(record: DebtRecord, date: LocalDate): Long {
        if (date < record.startDate) return 0L
        if (record.type == DebtType.PLEDGE) return PledgeCalculator.statusOn(record, date).owed
        return loanStatus(record, date).balance
    }

    /**
     * 預計還清日（剩餘變成 0 的那一期繳款日，含利率調整和全部的剩餘本金校正）。
     * 有期數時最晚是最後一期；月付金比期數算的多時會提早。
     * 沒期數也沒月付金、或月付金不夠付利息（100 年內還不完）時 null。質押是 null。
     */
    fun payoffDate(record: DebtRecord): LocalDate? {
        if (record.type == DebtType.PLEDGE) return null
        val walker = LoanWalker(record)
        while (walker.hasNextPeriod) {
            walker.payNext()
            if (walker.paidOff) return dueDate(record, walker.period)
        }
        return null
    }

    /**
     * 一期一期往下算貸款。第 k 期用「生效日早於第 k 期繳款日」的最新利率；
     * 每期利息 = 剩餘本金 × 年利率 ÷ 12（四捨五入到元），月付金扣掉利息拿去還本金；
     * 有期數時繳完最後一期就是 0（吸收四捨五入的差）。
     * 剩餘本金校正：那天以前到期的期數算完之後，剩餘直接換成銀行的數字（2026-12-22）。
     *
     * @param asOf 只套用這天（含）以前的校正；null = 全部（算預計還清日用）
     */
    private class LoanWalker(private val record: DebtRecord, asOf: LocalDate? = null) {
        private val changes = record.rateChanges.sortedBy { it.effectiveDate }
        private var nextChange = 0
        private val lastPeriod = record.termMonths ?: MAX_PERIODS

        /** (校正那天已經到期幾期, 校正)，照日期排 */
        private val corrections = record.balanceCorrections
            .filter { asOf == null || it.date <= asOf }
            .sortedBy { it.date }
            .map { paymentsMade(record, it.date) to it }
        private var nextCorrection = 0

        /** 已經算過幾期 */
        var period = 0
            private set
        var balance = record.principal
            private set
        var ratePpm = record.annualRatePpm
            private set
        var payment: Long? = monthlyPayment(record)
            private set
        var paymentIsComputed = record.monthlyPayment == null && record.termMonths != null
            private set
        var lastChange: RateChange? = null
            private set
        var lastCorrection: BalanceCorrection? = null
            private set

        /** 還有校正沒套用時不算還清（App 算到 0 但銀行說還有剩） */
        val paidOff: Boolean get() = period > 0 && balance <= 0L && nextCorrection >= corrections.size
        val hasNextPeriod: Boolean get() = period < lastPeriod && !paidOff

        init {
            applyCorrections()
        }

        /** 套用已經算到那一期的校正；月付金是用期數算的話，用校正後的剩餘重算 */
        private fun applyCorrections() {
            while (nextCorrection < corrections.size && corrections[nextCorrection].first <= period) {
                val correction = corrections[nextCorrection++].second
                balance = correction.balance
                lastCorrection = correction
                val remainingPeriods = record.termMonths?.let { it - period }
                if (paymentIsComputed && remainingPeriods != null && remainingPeriods > 0) {
                    payment = amortizedPayment(balance, ratePpm, remainingPeriods)
                }
            }
        }

        /** 套用第 period + 1 期要用的利率調整（生效日早於那一期的繳款日） */
        fun applyChangesForNextPeriod() {
            val nextDue = dueDate(record, period + 1)
            while (nextChange < changes.size && changes[nextChange].effectiveDate < nextDue) {
                val change = changes[nextChange++]
                ratePpm = change.annualRatePpm
                lastChange = change
                val remainingPeriods = record.termMonths?.let { it - period }
                val fixed = change.monthlyPayment
                if (fixed != null) {
                    payment = fixed
                    paymentIsComputed = false
                } else if (remainingPeriods != null && remainingPeriods > 0) {
                    payment = amortizedPayment(balance, ratePpm, remainingPeriods)
                    paymentIsComputed = true
                }
                // 沒期數也沒填月付金：沿用原本的月付金
            }
        }

        /** 這一期（第 period 期）的利息：每月固定 = 年利率 ÷ 12；實際天數 = 年利率 ÷ 365 × 上一期到這一期的天數 */
        private fun periodInterest(balance: Long): Long = when (record.interestMethod) {
            InterestMethod.MONTHLY -> (balance * monthlyRate(ratePpm)).roundToLong()
            InterestMethod.ACTUAL_DAYS -> {
                val days = dueDate(record, period - 1).daysUntil(dueDate(record, period))
                (balance * (ratePpm / 1_000_000.0) / 365.0 * days).roundToLong()
            }
        }

        /** 繳下一期；沒有月付金時剩餘不變 */
        fun payNext() {
            applyChangesForNextPeriod()
            period++
            val pay = payment
            if (pay != null) {
                val interest = periodInterest(balance)
                balance = balance + interest - pay
                if (balance < 0L || period == record.termMonths) balance = 0L
            }
            applyCorrections()
        }
    }

    /** 全部負債在 date 那天的合計 */
    fun totalDebt(records: List<DebtRecord>, date: LocalDate): Long =
        records.sumOf { remainingBalance(it, date) }

    /** 這個月要付多少：還沒還清的貸款月付金（照利率調整後的）＋質押利息；還沒開始的不算 */
    fun monthlyOutflow(records: List<DebtRecord>, date: LocalDate): Long =
        records.filter { remainingBalance(it, date) > 0L }.sumOf { record ->
            when (record.type) {
                DebtType.PLEDGE -> pledgeMonthlyInterest(record, date)
                DebtType.LOAN -> loanStatus(record, date).payment ?: 0L
            }
        }

    /**
     * 質押維持率（%）= 質押股數 × 現價 ÷ 借款 × 100。沒填股票、沒有報價、或只補擔保品（借款 0）時 null。
     * 券商的實際算法和追繳線以券商為準，這裡只是參考。
     */
    fun pledgeMaintenancePercent(record: DebtRecord, price: Double?): Double? {
        if (record.type != DebtType.PLEDGE) return null
        val shares = record.pledgedShares ?: return null
        if (price == null || record.principal <= 0L) return null
        return shares * price / record.principal * 100.0
    }
}
