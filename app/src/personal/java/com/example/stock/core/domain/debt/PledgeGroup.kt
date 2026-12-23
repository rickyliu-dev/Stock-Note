package com.example.stock.core.domain.debt

import java.math.BigDecimal
import kotlinx.datetime.LocalDate

/** 一家質押公司的維持率怎麼算（2026-12-23） */
enum class PledgeRatioMode(val label: String) {
    /** 整家一起算：全部質押股票市值 ÷ 全部借款 */
    COMBINED("整合"),

    /** 每一筆各自算 */
    SEPARATE("單筆")
}

/** 質押公司（2026-12-23）：沒有自己的資料表，用質押紀錄的名稱認 */
object PledgeCompany {
    /** 同一家的判斷：不看空白（含全形）和英文大小寫，「元大 證金」和「元大證金」是同一家 */
    fun keyOf(name: String): String = name.filterNot { it.isWhitespace() }.lowercase()
}

/**
 * 一家公司的整合維持率（2026-12-23）。寧可算低或不算，不會因為缺資料看起來比較安全：
 * - 沒填質押股票的：借款照算、股票當 0，所以算出來只會偏低。
 * - 有填股票但還沒有報價的：不知道值多少，整個先不算（[percent] 是 null）。
 * - 借款日還沒到的：借款和股票都不算。
 *
 * @param percent 整合維持率（%）；缺報價、每一筆都沒填股票、或都還沒開始時 null
 * @param counted 有算進去的（借款日已經到的）
 * @param missingStock [counted] 裡沒填質押股票的
 * @param missingQuoteSymbols [counted] 裡還沒有報價的股票代號
 * @param notStarted 借款日還沒到、沒算進去的
 */
data class PledgeCombinedRatio(
    val percent: Double?,
    val counted: List<DebtRecord>,
    val missingStock: List<DebtRecord>,
    val missingQuoteSymbols: List<String>,
    val notStarted: List<DebtRecord>
) {
    /** 算進去而且有填股票的 */
    val withStock: List<DebtRecord> get() = counted - missingStock.toSet()

    companion object {
        fun of(records: List<DebtRecord>, quotes: Map<String, BigDecimal>, today: LocalDate): PledgeCombinedRatio {
            val (notStarted, counted) = records.partition { today < it.startDate }
            val (withStock, missingStock) = counted.partition { it.pledgedSymbol != null && it.pledgedShares != null }
            val missingQuotes = withStock.mapNotNull { it.pledgedSymbol }
                .distinct()
                .filter { (quotes[it]?.signum() ?: 0) <= 0 }
            val loan = counted.sumOf { it.principal }
            val percent = if (withStock.isEmpty() || missingQuotes.isNotEmpty() || loan <= 0L) {
                null
            } else {
                val value = withStock.sumOf { (it.pledgedShares ?: 0L) * (quotes[it.pledgedSymbol]?.toDouble() ?: 0.0) }
                value / loan * 100.0
            }
            return PledgeCombinedRatio(percent, counted, missingStock, missingQuotes, notStarted)
        }
    }
}

/**
 * 同一家公司的質押（2026-12-23）。
 * @param key 公司的認法，見 [PledgeCompany.keyOf]
 * @param name 顯示的名稱（第一筆填的寫法）
 */
data class PledgeGroup(
    val key: String,
    val name: String,
    val mode: PledgeRatioMode,
    val records: List<DebtRecord>,
    val combined: PledgeCombinedRatio
) {
    /** 提醒和通知要不要看整合的數字；選了整合但算不出來時退回單筆，免得缺一個報價就整家都不提醒 */
    val usesCombined: Boolean get() = mode == PledgeRatioMode.COMBINED && combined.percent != null

    companion object {
        /**
         * 把質押照公司分組，順序照每家第一筆出現的位置；貸款不理。
         * @param separateCompanies 選了「單筆」的公司（[PledgeCompany.keyOf]）；其他都是整合
         */
        fun groupsOf(
            records: List<DebtRecord>,
            quotes: Map<String, BigDecimal>,
            today: LocalDate,
            separateCompanies: Set<String>
        ): List<PledgeGroup> = records
            .filter { it.type == DebtType.PLEDGE }
            .groupBy { PledgeCompany.keyOf(it.name) }
            .map { (key, sameCompany) ->
                PledgeGroup(
                    key = key,
                    name = sameCompany.first().name,
                    mode = if (key in separateCompanies) PledgeRatioMode.SEPARATE else PledgeRatioMode.COMBINED,
                    records = sameCompany,
                    combined = PledgeCombinedRatio.of(sameCompany, quotes, today)
                )
            }
    }
}
