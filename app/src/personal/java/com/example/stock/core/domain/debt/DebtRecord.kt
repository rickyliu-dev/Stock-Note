package com.example.stock.core.domain.debt

import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

/** 負債的種類（2026-12-18） */
enum class DebtType(val label: String) {
    /** 股票質押：只繳利息，借款金額不會自己變少 */
    PLEDGE("質押"),

    /** 信貸、學貸、親友借款等：固定利率、每月繳一期 */
    LOAN("貸款")
}

/** 貸款每期利息怎麼算（2026-12-22） */
enum class InterestMethod(val label: String) {
    /** 剩餘本金 × 年利率 ÷ 12，每期一樣（自己算的借款、多數試算表） */
    MONTHLY("每月固定"),

    /** 剩餘本金 × 年利率 ÷ 365 × 上次繳款日到這次的天數（很多銀行信貸這樣算） */
    ACTUAL_DAYS("實際天數")
}

/**
 * 一筆負債（2026-12-18，朝「一個 App 記下所有資產和負債」的第一步）。
 *
 * @param principal 質押：目前借款金額（還一部分時直接改這個數字），0 = 只補擔保品、沒有借款（2026-12-24）；貸款：原始本金
 * @param annualRatePpm 年利率，ppm（百萬分之一）：2.4% → 24,000、0.775% → 7,750；0 代表不算利息（例如向親友借）。
 *   2026-12-22 起從 bp 改成 ppm，才能填到三位小數（最多四位）
 *   貸款有 [rateChanges] 時，這是撥款時的利率

 * @param startDate 質押：借款日；貸款：撥款日，之後每月同一天繳一期（31 號遇到小月算月底）
 * @param pledgeCompanyId 質押屬於哪家公司（[PledgeCompany.id]），這時 name 就是公司名稱；貸款是 null（2026-12-23）
 * @param termMonths 貸款期數（月）；質押、或沒有固定期數的貸款是 null
 * @param monthlyPayment 貸款月付金（自己填的，例如銀行通知單上的數字）；null 代表用本息平均攤還算
 * @param pledgedSymbol 質押的股票代號（選填，有填才能算維持率）
 * @param pledgedShares 質押的股數（選填，和代號一起填）
 * @param rateChanges 利率調整，照生效日由舊到新（貸款 2026-12-20，質押 2026-12-24）
 * @param balanceCorrections 校正成銀行、券商的數字，照日期由舊到新：貸款是剩餘本金（2026-12-22），質押是未付利息（2026-12-24）
 * @param principalChanges 質押還款、再借的紀錄，照日期由舊到新（2026-12-24）；貸款沒有
 * @param interestMethod 貸款每期利息的算法（2026-12-22）；質押固定 MONTHLY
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
    val rateChanges: List<RateChange> = emptyList(),
    val balanceCorrections: List<BalanceCorrection> = emptyList(),
    val interestMethod: InterestMethod = InterestMethod.MONTHLY,
    val pledgeCompanyId: Long? = null,
    val principalChanges: List<PrincipalChange> = emptyList()
) {
    /** 只壓股票進去提升這家的整合維持率、沒有借款（2026-12-24）；借款還清但股票還押著時也是 */
    val isCollateralOnly: Boolean get() = type == DebtType.PLEDGE && principal == 0L
}

/**
 * 貸款的一次利率調整（2026-12-20）。
 *
 * 繳款日在生效日之後的那一期開始用新利率（不按天數拆算）。
 * 那一期起的月付金：有填 [monthlyPayment] 就用填的（銀行通知單上的數字）；
 * 沒填時，有期數的貸款用「當時剩餘本金、新利率、剩下的期數」重算本息平均攤還，
 * 沒期數的貸款沿用原本的月付金。
 *
 * 質押（2026-12-24）從生效日那天起每天用新利率算利息，沒有月付金。
 *
 * @param annualRatePpm 新的年利率，ppm
 */
@Serializable
data class RateChange(
    val effectiveDate: LocalDate,
    val annualRatePpm: Long,
    val monthlyPayment: Long? = null
)

/**
 * 貸款的一次剩餘本金校正（2026-12-22）：銀行在 [date] 那天顯示還欠 [balance] 元。
 *
 * App 算的攤還和銀行的不會一模一樣（銀行按天數算利息、四捨五入不同），
 * 所以可以每一期都填銀行的數字：那天以前到期的期數算已繳，從校正的數字接著往下算。
 * 月付金是用期數算的時候，會用校正後的剩餘和剩下的期數重算；自己填的月付金不變。
 *
 * 質押（2026-12-24）的 [balance] 是券商顯示的未付利息，從那天起接著每天累計；利息繳掉了就填 0。
 */
@Serializable
data class BalanceCorrection(
    val date: LocalDate,
    val balance: Long
)

/**
 * 質押改過一次借款金額：還一部分或再借（2026-12-24）。[date] 之前是 [before] 元，那天起是下一次改之前的金額，
 * 沒有下一次就是 [DebtRecord.principal]。有這個紀錄，改金額前的利息才不會用新金額重算。
 */
@Serializable
data class PrincipalChange(
    val date: LocalDate,
    val before: Long
)
