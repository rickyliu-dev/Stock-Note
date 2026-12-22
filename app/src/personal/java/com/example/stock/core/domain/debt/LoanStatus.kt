package com.example.stock.core.domain.debt

/**
 * 貸款在某一天的狀態（2026-12-20，含利率調整），由 [DebtCalculator.loanStatus] 算出。
 *
 * @param paymentsMade 已繳幾期（提早還清時停在還清那一期）
 * @param balance 剩餘本金（元）
 * @param annualRatePpm 下一期用的年利率，ppm
 * @param payment 下一期的月付金；沒期數也沒月付金時 null
 * @param paymentIsComputed 月付金是用期數算的（不是自己填的）
 * @param lastRateChange 已經套用的最近一次利率調整；沒調整過時 null
 * @param lastCorrection 已經套用的最近一次剩餘本金校正；沒校正過時 null
 */
data class LoanStatus(
    val paymentsMade: Int,
    val balance: Long,
    val annualRatePpm: Long,
    val payment: Long?,
    val paymentIsComputed: Boolean,
    val lastRateChange: RateChange?,
    val lastCorrection: BalanceCorrection? = null
)
