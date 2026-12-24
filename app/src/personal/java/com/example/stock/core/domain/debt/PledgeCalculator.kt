package com.example.stock.core.domain.debt

import kotlin.math.roundToLong
import kotlinx.datetime.LocalDate
import kotlinx.datetime.daysUntil

/**
 * 質押在某一天的狀態（2026-12-24），由 [PledgeCalculator.statusOn] 算出。
 *
 * @param principal 那天的借款金額；借款日之前是 0
 * @param accruedInterest 到那天累計的未付利息（元）
 * @param annualRatePpm 那天的年利率
 * @param accrualStart 利息從哪天開始累計：借款日，或最近一次校正的日期
 * @param lastRateChange 已經生效的最近一次利率調整；沒有時 null
 * @param lastCorrection 最近一次未付利息校正；沒有時 null
 */
data class PledgeStatus(
    val principal: Long,
    val accruedInterest: Long,
    val annualRatePpm: Long,
    val accrualStart: LocalDate,
    val lastRateChange: RateChange?,
    val lastCorrection: BalanceCorrection?
) {
    /** 還欠多少 = 借款 + 未付利息 */
    val owed: Long get() = principal + accruedInterest
}

/**
 * 質押每日計息的純計算（2026-12-24），單利：
 *
 * - 每天利息 = 那天的借款 × 那天的年利率 ÷ 365（閏年也除以 365）。
 * - 借款日當天算第一天，所以隔天看到第一天的利息；還款那天不算（算頭不算尾）。
 * - 利率調整、改借款金額：從生效日那天起用新的，之前的日子不重算。
 * - 未付利息校正：那天直接換成券商的數字（繳掉了就是 0），從那天起接著累計。
 * - 全部加起來才四捨五入到元。
 */
object PledgeCalculator {

    private const val DAYS_PER_YEAR = 365.0

    /** date 那天的借款金額：找 date 之後第一次改金額，改之前的就是；之後沒改過就是現在的金額 */
    fun principalOn(record: DebtRecord, date: LocalDate): Long {
        if (date < record.startDate) return 0L
        return record.principalChanges.sortedBy { it.date }.firstOrNull { it.date > date }?.before ?: record.principal
    }

    /** date 那天的年利率；借款日之前也用借款時的利率 */
    fun rateOn(record: DebtRecord, date: LocalDate): Long =
        lastRateChange(record, date)?.annualRatePpm ?: record.annualRatePpm

    fun statusOn(record: DebtRecord, date: LocalDate): PledgeStatus {
        val correction = record.balanceCorrections.filter { it.date <= date }.maxByOrNull { it.date }
        val from = correction?.date ?: record.startDate
        val interest = (correction?.balance ?: 0L) + interestBetween(record, from, date)
        return PledgeStatus(
            principal = principalOn(record, date),
            accruedInterest = interest.roundToLong(),
            annualRatePpm = rateOn(record, date),
            accrualStart = from,
            lastRateChange = lastRateChange(record, date),
            lastCorrection = correction
        )
    }

    private fun lastRateChange(record: DebtRecord, date: LocalDate): RateChange? =
        record.rateChanges.filter { it.effectiveDate <= date }.maxByOrNull { it.effectiveDate }

    /** from（含）到 to（不含）每天的利息合計；利率或金額有變的日子切成一段一段算 */
    private fun interestBetween(record: DebtRecord, from: LocalDate, to: LocalDate): Double {
        if (to <= from) return 0.0
        val cuts = (record.rateChanges.map { it.effectiveDate } + record.principalChanges.map { it.date })
            .filter { it > from && it < to }
        return (cuts + from + to).distinct().sorted().zipWithNext { start, end ->
            principalOn(record, start) * (rateOn(record, start) / 1_000_000.0) / DAYS_PER_YEAR * start.daysUntil(end)
        }.sum()
    }
}
