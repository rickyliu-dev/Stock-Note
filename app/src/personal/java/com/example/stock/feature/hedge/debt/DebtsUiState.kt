package com.example.stock.feature.hedge.debt

import com.example.stock.core.domain.debt.BalanceCorrection
import com.example.stock.core.domain.debt.DebtCalculator
import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.debt.PledgeAlertLevel
import com.example.stock.core.domain.debt.PledgeAlertThresholds
import com.example.stock.core.domain.debt.RateChange
import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/**
 * 一筆負債顯示用的數字（2026-12-18）。
 *
 * @param remaining 今天還欠多少
 * @param monthly 貸款：現在的月付金（照利率調整）；質押：每月利息；貸款沒期數也沒填月付金時 null
 * @param monthlyIsComputed 貸款月付金是用期數算的（不是自己填的）
 * @param paymentsMade 貸款已繳幾期
 * @param payoffDate 貸款預計還清日
 * @param currentRatePpm 現在的年利率（貸款照利率調整；質押就是填的利率）
 * @param lastRateChange 貸款已經套用的最近一次利率調整；沒調整過時 null
 * @param upcomingRateChange 貸款還沒套用的下一次利率調整（先記好的）；沒有時 null
 * @param lastCorrection 貸款已經套用的最近一次剩餘本金校正；沒有時 null
 * @param price 質押股票現價（沒填股票或沒有報價時 null）
 * @param maintenancePercent 質押維持率（%）
 * @param alertLevel 維持率在哪一段（照設定的兩條提醒線）；沒有維持率時 null
 */
data class DebtRow(
    val record: DebtRecord,
    val remaining: Long,
    val monthly: Long?,
    val monthlyIsComputed: Boolean,
    val paymentsMade: Int,
    val payoffDate: LocalDate?,
    val currentRatePpm: Long,
    val lastRateChange: RateChange?,
    val upcomingRateChange: RateChange?,
    val lastCorrection: BalanceCorrection?,
    val price: BigDecimal?,
    val maintenancePercent: Double?,
    val alertLevel: PledgeAlertLevel?,
    val notStarted: Boolean
) {
    companion object {
        fun of(
            record: DebtRecord,
            today: LocalDate,
            quotes: Map<String, BigDecimal>,
            thresholds: PledgeAlertThresholds = PledgeAlertThresholds.DEFAULT
        ): DebtRow {
            val price = record.pledgedSymbol?.let { quotes[it] }
            val maintenance = DebtCalculator.pledgeMaintenancePercent(record, price?.toDouble())
            val loan = if (record.type == DebtType.LOAN) DebtCalculator.loanStatus(record, today) else null
            val lastChange = loan?.lastRateChange
            return DebtRow(
                record = record,
                remaining = DebtCalculator.remainingBalance(record, today),
                monthly = when (record.type) {
                    DebtType.PLEDGE -> DebtCalculator.pledgeMonthlyInterest(record)
                    DebtType.LOAN -> loan?.payment
                },
                monthlyIsComputed = loan?.paymentIsComputed == true,
                paymentsMade = loan?.paymentsMade ?: 0,
                payoffDate = DebtCalculator.payoffDate(record),
                currentRatePpm = loan?.annualRatePpm ?: record.annualRatePpm,
                lastRateChange = lastChange,
                upcomingRateChange = record.rateChanges.firstOrNull { change ->
                    lastChange == null || change.effectiveDate > lastChange.effectiveDate
                },
                lastCorrection = loan?.lastCorrection,
                price = price,
                maintenancePercent = maintenance,
                alertLevel = maintenance?.let { thresholds.levelOf(it) },
                notStarted = today < record.startDate
            )
        }
    }
}

/**
 * 質押和貸款頁（2026-12-18）。
 * @param isLoaded false 時顯示讀取中
 * @param monthlyOutflow 這個月要付：貸款月付金＋質押利息（還清或還沒開始的不算）
 * @param thresholds 質押維持率的兩條提醒線（資產頁右上角齒輪可改）
 */
data class DebtsUiState(
    val isLoaded: Boolean = false,
    val today: LocalDate? = null,
    val pledges: List<DebtRow> = emptyList(),
    val loans: List<DebtRow> = emptyList(),
    val totalDebt: Long = 0L,
    val monthlyOutflow: Long = 0L,
    val thresholds: PledgeAlertThresholds = PledgeAlertThresholds.DEFAULT
)
