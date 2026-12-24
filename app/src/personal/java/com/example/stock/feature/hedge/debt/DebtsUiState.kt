package com.example.stock.feature.hedge.debt

import com.example.stock.core.domain.debt.BalanceCorrection
import com.example.stock.core.domain.debt.DebtCalculator
import com.example.stock.core.domain.debt.DebtRecord
import com.example.stock.core.domain.debt.DebtType
import com.example.stock.core.domain.debt.PledgeAlertLevel
import com.example.stock.core.domain.debt.PledgeAlertThresholds
import com.example.stock.core.domain.debt.PledgeCalculator
import com.example.stock.core.domain.debt.PledgeCombinedRatio
import com.example.stock.core.domain.debt.PledgeCompany
import com.example.stock.core.domain.debt.PledgeGroup
import com.example.stock.core.domain.debt.PledgeRatioMode
import com.example.stock.core.domain.debt.PledgeStatus
import com.example.stock.core.domain.debt.RateChange
import java.math.BigDecimal
import java.math.RoundingMode
import kotlinx.datetime.LocalDate

/**
 * 一筆負債顯示用的數字（2026-12-18）。
 *
 * @param remaining 今天還欠多少（質押含累計的未付利息）
 * @param pledge 質押今天的借款、未付利息、利率；貸款和借款日還沒到的是 null（2026-12-24）
 * @param monthly 貸款：現在的月付金（照利率調整）；質押：每月利息；貸款沒期數也沒填月付金時 null
 * @param monthlyIsComputed 貸款月付金是用期數算的（不是自己填的）
 * @param paymentsMade 貸款已繳幾期
 * @param payoffDate 貸款預計還清日
 * @param currentRatePpm 現在的年利率（照利率調整）
 * @param lastRateChange 已經套用的最近一次利率調整；沒調整過時 null
 * @param upcomingRateChange 還沒套用的下一次利率調整（先記好的）；沒有時 null
 * @param lastCorrection 已經套用的最近一次校正（貸款是剩餘本金、質押是未付利息）；沒有時 null
 * @param price 質押股票現價（沒填股票或沒有報價時 null）
 * @param maintenancePercent 質押維持率（%）
 * @param alertLevel 維持率在哪一段（照設定的兩條提醒線）；沒有維持率時 null
 */
data class DebtRow(
    val record: DebtRecord,
    val remaining: Long,
    val pledge: PledgeStatus?,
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
    /** 質押股票市值（元）= 股數 × 現價；沒填股票或沒有報價時 null */
    val pledgedValue: Long?
        get() = price?.let { p -> record.pledgedShares?.let { p.multiply(BigDecimal(it)).setScale(0, RoundingMode.HALF_UP).toLong() } }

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
            val notStarted = today < record.startDate
            val pledge = if (record.type == DebtType.PLEDGE && !notStarted) PledgeCalculator.statusOn(record, today) else null
            val lastChange = loan?.lastRateChange ?: pledge?.lastRateChange
            return DebtRow(
                record = record,
                remaining = DebtCalculator.remainingBalance(record, today),
                pledge = pledge,
                monthly = when (record.type) {
                    DebtType.PLEDGE -> DebtCalculator.pledgeMonthlyInterest(record, today)
                    DebtType.LOAN -> loan?.payment
                },
                monthlyIsComputed = loan?.paymentIsComputed == true,
                paymentsMade = loan?.paymentsMade ?: 0,
                payoffDate = DebtCalculator.payoffDate(record),
                currentRatePpm = loan?.annualRatePpm ?: pledge?.annualRatePpm ?: record.annualRatePpm,
                lastRateChange = lastChange,
                upcomingRateChange = record.rateChanges.firstOrNull { change ->
                    lastChange == null || change.effectiveDate > lastChange.effectiveDate
                },
                lastCorrection = loan?.lastCorrection ?: pledge?.lastCorrection,
                price = price,
                maintenancePercent = maintenance,
                alertLevel = maintenance?.let { thresholds.levelOf(it) },
                notStarted = notStarted
            )
        }
    }
}

/**
 * 一家質押公司顯示用的數字（2026-12-23）。
 *
 * @param rows 這家的每一筆；還沒有質押時是空的
 * @param totalLoan 借款合計，不含利息（借款日還沒到的不算）
 * @param totalInterest 累計的未付利息合計
 * @param combined 整合維持率和算不進去的原因
 * @param combinedLevel 整合維持率在哪一段；算不出來時 null
 * @param usesCombined 提醒看整合的數字；false 時看每一筆自己的
 */
data class PledgeGroupRow(
    val company: PledgeCompany,
    val rows: List<DebtRow>,
    val totalLoan: Long,
    val totalInterest: Long,
    val combined: PledgeCombinedRatio,
    val combinedLevel: PledgeAlertLevel?,
    val usesCombined: Boolean
) {
    val hasMany: Boolean get() = rows.size > 1

    /** false = 找不到公司的質押（不會發生，保險用），不能改公司 */
    val hasCompany: Boolean get() = company.id != 0L

    /** 只有一筆時兩種算法一樣，提醒直接寫在那一筆；多筆而且用整合時寫在公司那邊 */
    val rowsShowAlert: Boolean get() = !hasMany || !usesCombined

    /** 維持率算法下面的說明：沒有維持率、或兩種算法沒差的時候 */
    fun modeHint(): String? = when {
        rows.isEmpty() -> "這家還沒有質押。"
        combined.hasOnlyCollateral -> "這家現在只有擔保品、沒有借款，所以沒有維持率。"
        !hasMany -> "現在只有一筆，兩種算出來一樣。"
        else -> null
    }

    /** 整合維持率下面的說明：缺了什麼、怎麼算的；沒有要說的就是空的 */
    fun combinedHints(): List<String> {
        if (!hasMany || company.ratioMode != PledgeRatioMode.COMBINED || combined.hasOnlyCollateral) return emptyList()
        return buildList {
            when {
                combined.missingQuoteSymbols.isNotEmpty() -> add(
                    "還沒有 ${combined.missingQuoteSymbols.joinToString("、")} 的報價，整合維持率先不算，提醒先照單筆；到首頁更新報價後就會算。"
                )
                combined.counted.isNotEmpty() && combined.withStock.isEmpty() -> add("都沒填質押股票，算不出整合維持率。")
                combined.missingStock.isNotEmpty() -> add(
                    "有 ${combined.missingStock.size} 筆沒填質押股票：借款照算、股票當 0，實際可能比較高。那筆如果另外有押股票，點進去補上。"
                )
            }
            if (combined.unpricedCollateral.isNotEmpty()) {
                val symbols = combined.unpricedCollateral.mapNotNull { it.pledgedSymbol }.distinct().joinToString("、")
                add("還沒有 $symbols 的報價，這筆擔保品先不算，實際維持率會更高；到首頁更新報價後就會算進去。")
            }
            if (combined.notStarted.isNotEmpty()) add("有 ${combined.notStarted.size} 筆日期還沒到，借款和股票都先不算。")
            val lower = lowerAloneCount()
            if (lower > 0) add("有 $lower 筆單獨看已經低於提醒線。這家如果不能整合計算，改選「單筆」。")
        }
    }

    /**
     * 整合看起來沒事，但單獨看落在更低那一段的有幾筆（怕這家其實不能整合）。
     * 已經補了擔保品時不提醒：本來就是靠整家一起算才拉高的
     */
    private fun lowerAloneCount(): Int {
        if (combined.counted.any { it.isCollateralOnly }) return 0
        val level = combinedLevel ?: return 0
        return rows.count { row -> !row.notStarted && row.alertLevel != null && row.alertLevel > level }
    }

    companion object {
        fun of(group: PledgeGroup, rowsById: Map<Long, DebtRow>, thresholds: PledgeAlertThresholds): PledgeGroupRow {
            val rows = group.records.mapNotNull { rowsById[it.id] }
            return PledgeGroupRow(
                company = group.company,
                rows = rows,
                totalLoan = rows.sumOf { it.pledge?.principal ?: 0L },
                totalInterest = rows.sumOf { it.pledge?.accruedInterest ?: 0L },
                combined = group.combined,
                combinedLevel = group.combined.percent?.let { thresholds.levelOf(it) },
                usesCombined = group.usesCombined
            )
        }
    }
}

/**
 * 質押和貸款頁（2026-12-18）。
 * @param isLoaded false 時顯示讀取中
 * @param pledges 質押，照公司分（2026-12-23）；還沒有質押的公司也在裡面
 * @param pledgeInterest totalDebt 裡面質押的未付利息
 * @param monthlyOutflow 這個月要付：貸款月付金＋質押利息（還清或還沒開始的不算）
 * @param thresholds 質押維持率的兩條提醒線（資產頁右上角齒輪可改）
 */
data class DebtsUiState(
    val isLoaded: Boolean = false,
    val today: LocalDate? = null,
    val pledges: List<PledgeGroupRow> = emptyList(),
    val companies: List<PledgeCompany> = emptyList(),
    val loans: List<DebtRow> = emptyList(),
    val totalDebt: Long = 0L,
    val pledgeInterest: Long = 0L,
    val monthlyOutflow: Long = 0L,
    val thresholds: PledgeAlertThresholds = PledgeAlertThresholds.DEFAULT
)
