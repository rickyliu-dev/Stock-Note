package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionDonationProgress
import com.example.stock.core.domain.hedge.model.OptionIncomeAllocation
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionRentSplit
import com.example.stock.core.domain.hedge.model.OptionReserveClear
import com.example.stock.core.domain.hedge.model.OptionSpendSplit
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 收租的資金分配（卡 57，架構 15.4；2026-12-14 決定，依未來人 12/14 群組說明與 Ricky 的固定比例）。
 *
 * 每一組（一列價差），取利 T、最大虧損 M：
 * ```
 * 預留金 R = min(T, M)，沒取利是 0
 * 取利可用 += T − R                           → 可花 / 買回現貨（記錄取利當時的取利可花比例）
 * 未平倉   ：預留 += R
 * 已平倉 P ：S = R + P
 *            S > 0：租金 += max(P, 0)            → 留存 / 買回現貨 / 可花（平倉當時的比例）
 *                   退回的預留金 += S − max(P, 0) → 可花 / 買回現貨（平倉當時的取利可花比例）
 *            S < 0：超過預留金的虧損 += −S       → 先從留存扣
 * v36 以前平倉的組：整個 S 照舊規則分三份
 * ```
 * 比例存在每一組上（OptionRatioStamper），這裡不看現在設定的比例，所以改設定不會動到以前的（2026-12-23）。
 * 可花欠額 = 可花應得 − 已花 − 已捐。
 * 虧損準備餘額 = 留存 − 超過預留金的虧損 − 已歸零（2026-12-24）；歸零只影響這個數字。
 * 捐款進度算的年份 = max(今年, 設定的捐款起始年)；撥款紀錄照日期的年份歸。
 */
object OptionIncomeAllocationCalculator {

    fun allocate(
        rows: List<OptionSpreadRow>,
        transfers: List<OptionIncomeTransfer>,
        config: OptionRentConfig,
        year: Int,
        reserveClears: List<OptionReserveClear> = emptyList()
    ): OptionIncomeAllocation {
        val settled = rows.mapNotNull(::settle).sortedBy { it.row.spread.closeDate }
        val backs = settled.filter { it.returned > 0L }
        val rentSplits = rentSplits(backs)

        fun total(kind: OptionIncomeTransferKind) = transfers.filter { it.kind == kind }.sumOf { it.amount }
        return OptionIncomeAllocation(
            takeProfitTotal = rows.sumOf { it.spread.takeProfitAmount ?: 0L },
            reserved = rows.filter { it.spread.isOpen || it.spread.realizedPnl == null }.sumOf { it.reserve },
            takeProfitSplits = spendSplits(
                rows.sortedBy { it.spread.takeProfitDate }
                    .map { it.spread.takeProfitSpendBpOrLegacy to (it.spread.takeProfitAmount ?: 0L) - it.reserve }
            ),
            reserveSplits = spendSplits(
                backs.mapNotNull { back -> back.ratio.reserveSpendBp?.let { it to back.reserveReturned } }
            ),
            rentSplits = rentSplits,
            legacyReserveInRent = backs.filter { it.ratio.reserveSpendBp == null }.sumOf { it.reserveReturned },
            lossBeyondReserve = settled.sumOf { maxOf(-it.returned, 0L) },
            spent = total(OptionIncomeTransferKind.SPEND),
            donatedTotal = total(OptionIncomeTransferKind.DONATE),
            boughtBack = total(OptionIncomeTransferKind.BUY_BACK),
            donation = donationProgress(transfers, config, year),
            // 最多清到留存那麼多：歸零後又修改或刪掉以前的組，留存變少時，餘額不會憑空變成負的
            lossReserveCleared = minOf(reserveClears.sumOf { it.amount }, rentSplits.sumOf { it.keep })
        )
    }

    /**
     * 一組平倉後的結果。
     *
     * @param returned S = 預留金 ＋ 已實現損益；負數是超過預留金的虧損
     * @param rent 租金 = max(已實現損益, 0)
     */
    private class Settled(val row: OptionSpreadRow, val returned: Long, val rent: Long) {
        val ratio get() = row.spread.settlementRatioOrLegacy
        val reserveReturned: Long get() = returned - rent
    }

    private val OptionSpreadRow.reserve: Long
        get() = OptionTakeProfitCalculator.reserve(spread.takeProfitAmount ?: 0L, figures.maxLoss)

    private fun settle(row: OptionSpreadRow): Settled? {
        val pnl = row.spread.realizedPnl
        if (row.spread.isOpen || pnl == null) return null
        return Settled(row, returned = row.reserve + pnl, rent = maxOf(pnl, 0L))
    }

    private fun spendSplits(amounts: List<Pair<Long, Long>>): List<OptionSpendSplit> =
        amounts.filter { (_, amount) -> amount > 0L }
            .groupBy({ it.first }, { it.second })
            .map { (bp, list) -> list.sum().let { OptionSpendSplit(spendBp = bp, amount = it, spend = share(it, bp)) } }

    private fun rentSplits(backs: List<Settled>): List<OptionRentSplit> =
        backs.map { back -> back.ratio to if (back.ratio.reserveSpendBp == null) back.returned else back.rent }
            .filter { (_, amount) -> amount > 0L }
            .groupBy({ (ratio, _) -> ratio.rentKeepBp to ratio.rentBuyBackBp }, { it.second })
            .map { (bp, list) ->
                val amount = list.sum()
                OptionRentSplit(
                    keepBp = bp.first,
                    buyBackBp = bp.second,
                    amount = amount,
                    keep = share(amount, bp.first),
                    buyBack = share(amount, bp.second)
                )
            }

    private fun donationProgress(transfers: List<OptionIncomeTransfer>, config: OptionRentConfig, year: Int): OptionDonationProgress {
        val donationYear = config.donationYear(year)
        val donated = transfers
            .filter { it.kind == OptionIncomeTransferKind.DONATE && it.date.year == donationYear }
            .sumOf { it.amount }
        return OptionDonationProgress(
            year = donationYear,
            target = config.donationYearlyTarget,
            donated = donated,
            remaining = (config.donationYearlyTarget - donated).coerceAtLeast(0L)
        )
    }

    /** amount × bp，四捨五入到元；amount ≤ 0 時是 0 */
    private fun share(amount: Long, bp: Long): Long {
        if (amount <= 0L) return 0L
        return BigDecimal.valueOf(amount)
            .multiply(BigDecimal.valueOf(bp.coerceIn(0L, 10_000L)))
            .movePointLeft(4)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
    }
}
