package com.example.stock.feature.hedge.debt

import com.example.stock.core.domain.debt.DebtCalculator
import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.debt.PledgeAlertLevel
import com.example.stock.core.domain.debt.PledgeAlertThresholds
import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/**
 * 一筆負債顯示用的數字（2026-12-18）。
 *
 * @param remaining 今天還欠多少
 * @param monthly 貸款：月付金；質押：每月利息；貸款沒期數也沒填月付金時 null
 * @param monthlyIsComputed 貸款月付金是用期數算的（不是自己填的）
 * @param paymentsMade 貸款已到期幾期
 * @param payoffDate 貸款預計還清日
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
            return DebtRow(
                record = record,
                remaining = DebtCalculator.remainingBalance(record, today),
                monthly = when (record.type) {
                    DebtType.PLEDGE -> DebtCalculator.pledgeMonthlyInterest(record)
                    DebtType.LOAN -> DebtCalculator.monthlyPayment(record)
                },
                monthlyIsComputed = record.type == DebtType.LOAN && record.monthlyPayment == null && record.termMonths != null,
                paymentsMade = DebtCalculator.paymentsMade(record, today),
                payoffDate = DebtCalculator.payoffDate(record),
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
