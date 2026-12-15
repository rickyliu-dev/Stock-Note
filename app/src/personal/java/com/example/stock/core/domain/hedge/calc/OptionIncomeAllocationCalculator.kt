package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionDonationProgress
import com.example.stock.core.domain.hedge.model.OptionIncomeAllocation
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.model.OptionRentConfig
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 收租的資金分配（卡 57，架構 15.4；2026-12-14 決定，依未來人 12/14 群組說明與 Ricky 的固定比例）。
 *
 * 每一組（一列價差），取利 T、最大虧損 M：
 * ```
 * 預留金 R = min(T, M)，沒取利是 0
 * 取利可用 += T − R                           → 可花 / 買回現貨（取利可花比例，預設 50%）
 * 未平倉   ：預留 += R
 * 已平倉 P ：S = R + P
 *            S > 0：結算回收 += S                → 留存 / 買回現貨 / 可花（預設各 1/3）
 *            S < 0：超過預留金的虧損 += −S       → 先從留存扣
 * ```
 * 可花欠額 = 可花應得 − 已花 − 已捐。
 * 捐款進度算的年份 = max(今年, 設定的捐款起始年)；撥款紀錄照日期的年份歸。
 */
object OptionIncomeAllocationCalculator {

    fun allocate(
        rows: List<OptionSpreadRow>,
        transfers: List<OptionIncomeTransfer>,
        config: OptionRentConfig,
        year: Int
    ): OptionIncomeAllocation {
        val donationYear = config.donationYear(year)
        var takeProfitTotal = 0L
        var reserved = 0L
        var takeProfitAvailable = 0L
        var settlementReturn = 0L
        var lossBeyondReserve = 0L
        rows.forEach { row ->
            val spread = row.spread
            val takeProfit = spread.takeProfitAmount ?: 0L
            val reserve = OptionTakeProfitCalculator.reserve(takeProfit, row.figures.maxLoss)
            takeProfitTotal += takeProfit
            takeProfitAvailable += takeProfit - reserve
            val pnl = spread.realizedPnl
            if (spread.isOpen || pnl == null) {
                reserved += reserve
            } else {
                val settled = reserve + pnl
                if (settled > 0L) settlementReturn += settled else lossBeyondReserve += -settled
            }
        }
        val takeProfitSpend = share(takeProfitAvailable, config.takeProfitSpendBp)
        val takeProfitBuyBack = takeProfitAvailable - takeProfitSpend
        val rentKeep = share(settlementReturn, config.rentKeepBp)
        val rentBuyBack = share(settlementReturn, config.rentBuyBackBp)
        val rentSpend = settlementReturn - rentKeep - rentBuyBack

        fun total(kind: OptionIncomeTransferKind) = transfers.filter { it.kind == kind }.sumOf { it.amount }
        val spent = total(OptionIncomeTransferKind.SPEND)
        val donatedTotal = total(OptionIncomeTransferKind.DONATE)
        val boughtBack = total(OptionIncomeTransferKind.BUY_BACK)
        val spendShare = takeProfitSpend + rentSpend
        val buyBackShare = takeProfitBuyBack + rentBuyBack
        val donatedThisYear = transfers
            .filter { it.kind == OptionIncomeTransferKind.DONATE && it.date.year == donationYear }
            .sumOf { it.amount }
        return OptionIncomeAllocation(
            takeProfitTotal = takeProfitTotal,
            reserved = reserved,
            takeProfitAvailable = takeProfitAvailable,
            takeProfitSpend = takeProfitSpend,
            takeProfitBuyBack = takeProfitBuyBack,
            settlementReturn = settlementReturn,
            rentKeep = rentKeep,
            rentBuyBack = rentBuyBack,
            rentSpend = rentSpend,
            lossBeyondReserve = lossBeyondReserve,
            lossReserveBalance = rentKeep - lossBeyondReserve,
            spendShare = spendShare,
            buyBackShare = buyBackShare,
            spent = spent,
            donatedTotal = donatedTotal,
            boughtBack = boughtBack,
            spendOwed = spendShare - spent - donatedTotal,
            buyBackOwed = buyBackShare - boughtBack,
            donation = OptionDonationProgress(
                year = donationYear,
                target = config.donationYearlyTarget,
                donated = donatedThisYear,
                remaining = (config.donationYearlyTarget - donatedThisYear).coerceAtLeast(0L)
            )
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
