package com.example.stock.core.domain.debt

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/**
 * 一家公司的整合維持率（2026-12-23）。寧可算低或不算，不會因為缺資料看起來比較安全：
 * - 沒填質押股票的：借款照算、股票當 0，所以算出來只會偏低。
 * - 有填股票但還沒有報價的：不知道值多少，整個先不算（[percent] 是 null）。
 * - 只補擔保品的（沒有借款，2026-12-24）：股票市值算進去；還沒有報價時先不算那筆，維持率只會偏低。
 * - 日期還沒到的：借款和股票都不算。
 *
 * @param percent 整合維持率（%）；有借款的那幾筆缺報價、沒有股票可以算、沒有借款、或都還沒開始時 null
 * @param counted 有算進去的（日期已經到的）
 * @param missingStock [counted] 裡沒填質押股票的
 * @param missingQuoteSymbols [counted] 有借款的那幾筆裡，還沒有報價的股票代號
 * @param unpricedCollateral [counted] 裡只補擔保品、但還沒有報價所以沒算進去的
 * @param notStarted 借款日還沒到、沒算進去的
 */
data class PledgeCombinedRatio(
    val percent: Double?,
    val counted: List<DebtRecord>,
    val missingStock: List<DebtRecord>,
    val missingQuoteSymbols: List<String>,
    val unpricedCollateral: List<DebtRecord>,
    val notStarted: List<DebtRecord>
) {
    /** 算進去而且有填股票的 */
    val withStock: List<DebtRecord> get() = counted - missingStock.toSet()

    /** 只有擔保品、沒有借款：不會有維持率，也不用提醒 */
    val hasOnlyCollateral: Boolean get() = counted.isNotEmpty() && counted.all { it.isCollateralOnly }

    companion object {
        fun of(records: List<DebtRecord>, quotes: Map<String, BigDecimal>, today: LocalDate): PledgeCombinedRatio {
            val (notStarted, counted) = records.partition { today < it.startDate }
            val (withStock, missingStock) = counted.partition { it.pledgedSymbol != null && it.pledgedShares != null }
            val (priced, unpriced) = withStock.partition { (quotes[it.pledgedSymbol]?.signum() ?: 0) > 0 }
            val (unpricedCollateral, unpricedLoans) = unpriced.partition { it.isCollateralOnly }
            val missingQuotes = unpricedLoans.mapNotNull { it.pledgedSymbol }.distinct()
            val loan = counted.sumOf { it.principal }
            val percent = if (priced.isEmpty() || missingQuotes.isNotEmpty() || loan <= 0L) {
                null
            } else {
                val value = priced.sumOf { (it.pledgedShares ?: 0L) * (quotes[it.pledgedSymbol]?.toDouble() ?: 0.0) }
                value / loan * 100.0
            }
            return PledgeCombinedRatio(percent, counted, missingStock, missingQuotes, unpricedCollateral, notStarted)
        }
    }
}

/** 一家公司和它的質押（2026-12-23）；還沒有質押的公司 [records] 是空的 */
data class PledgeGroup(
    val company: PledgeCompany,
    val records: List<DebtRecord>,
    val combined: PledgeCombinedRatio
) {
    /** 提醒和通知要不要看整合的數字；選了整合但算不出來時退回單筆，免得缺一個報價就整家都不提醒 */
    val usesCombined: Boolean get() = company.ratioMode == PledgeRatioMode.COMBINED && combined.percent != null

    companion object {
        /**
         * 把質押放到各自的公司下面，順序照 [companies]；貸款不理。
         * 找不到公司的質押（不會發生，保險用）排在最後、每筆各自算，畫面和通知都不會漏掉借款。
         */
        fun groupsOf(
            records: List<DebtRecord>,
            quotes: Map<String, BigDecimal>,
            today: LocalDate,
            companies: List<PledgeCompany>
        ): List<PledgeGroup> {
            val pledges = records.filter { it.type == DebtType.PLEDGE }
            val byCompany = pledges.groupBy { it.pledgeCompanyId }
            val known = companies.map { it.id }.toSet()
            val withoutCompany = pledges.filter { it.pledgeCompanyId !in known }
                .groupBy { it.name }
                .map { (name, same) -> PledgeCompany(name = name, ratioMode = PledgeRatioMode.SEPARATE) to same }
            return (companies.map { it to byCompany[it.id].orEmpty() } + withoutCompany).map { (company, own) ->
                PledgeGroup(company, own, PledgeCombinedRatio.of(own, quotes, today))
            }
        }
    }
}
