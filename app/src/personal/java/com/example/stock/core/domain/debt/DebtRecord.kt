package com.example.stock.core.domain.debt

import kotlinx.datetime.LocalDate

/** 負債的種類（2026-12-18） */
enum class DebtType(val label: String) {
    /** 股票質押：只繳利息，借款金額不會自己變少 */
    PLEDGE("質押"),

    /** 信貸、學貸、親友借款等：固定利率、每月繳一期 */
    LOAN("貸款")
}

/**
 * 一筆負債（2026-12-18，朝「一個 App 記下所有資產和負債」的第一步）。
 *
 * @param principal 質押：目前借款金額（還一部分時直接改這個數字）；貸款：原始本金
 * @param annualRatePpm 年利率，ppm（百萬分之一）：2.4% → 24,000、0.775% → 7,750；0 代表不算利息（例如向親友借）。
 *   2026-12-22 起從 bp 改成 ppm，才能填到三位小數（最多四位）
 *   貸款有 [rateChanges] 時，這是撥款時的利率

 * @param startDate 質押：借款日；貸款：撥款日，之後每月同一天繳一期（31 號遇到小月算月底）
 * @param termMonths 貸款期數（月）；質押、或沒有固定期數的貸款是 null
 * @param monthlyPayment 貸款月付金（自己填的，例如銀行通知單上的數字）；null 代表用本息平均攤還算
 * @param pledgedSymbol 質押的股票代號（選填，有填才能算維持率）
 * @param pledgedShares 質押的股數（選填，和代號一起填）
 * @param rateChanges 貸款的利率調整，照生效日由舊到新（2026-12-20）；質押沒有（直接改年利率）
 */
data class DebtRecord(
    val id: Long = 0L,
    val type: DebtType,
    val name: String,
    val principal: Long,
    val annualRatePpm: Long,
    val startDate: LocalDate,
    val termMonths: Int? = null,
    val monthlyPayment: Long? = null,
    val pledgedSymbol: String? = null,
    val pledgedShares: Long? = null,
    val note: String = "",
    val rateChanges: List<RateChange> = emptyList()
)

/**
 * 貸款的一次利率調整（2026-12-20）。
 *
 * 繳款日在生效日之後的那一期開始用新利率（不按天數拆算）。
 * 那一期起的月付金：有填 [monthlyPayment] 就用填的（銀行通知單上的數字）；
 * 沒填時，有期數的貸款用「當時剩餘本金、新利率、剩下的期數」重算本息平均攤還，
 * 沒期數的貸款沿用原本的月付金。
 *
 * @param annualRatePpm 新的年利率，ppm
 */
data class RateChange(
    val effectiveDate: LocalDate,
    val annualRatePpm: Long,
    val monthlyPayment: Long? = null
)
