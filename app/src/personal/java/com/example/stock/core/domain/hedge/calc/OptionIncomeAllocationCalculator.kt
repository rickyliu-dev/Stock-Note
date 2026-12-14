package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.OptionIncomeAllocation
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.model.OptionSpreadRow
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * 收租的資金分配（卡 57，架構 15.4；2026-12-14 決定，依未來人 12/14 群組說明）。
 *
 * 每一組（一列價差）：
 * ```
 * 預留金 R   = 有取利時 min(取利 T, 最大虧損 M)，沒取利是 0
 * 未平倉     ：可用 += T − R，預留 += R
 * 已平倉 P   ：可用 += T + P      （虧滿 P = −M：R 付掉；虧一部分：剩下的 R 轉可用；沒被突破 P > 0：R 全轉可用，租金也算可用）
 *              超過預留金的虧損 += max(0, −P − R)
 * ```
 * 可花應得 = max(0, 可用) × 可花比例（四捨五入到元），買回現貨拿剩下的。
 */
object OptionIncomeAllocationCalculator {

    fun allocate(
        rows: List<OptionSpreadRow>,
        transfers: List<OptionIncomeTransfer>,
        spendBp: Long
    ): OptionIncomeAllocation {
        var takeProfitTotal = 0L
        var reserved = 0L
        var realizedTotal = 0L
        var lossBeyondReserve = 0L
        var available = 0L
        rows.forEach { row ->
            val spread = row.spread
            val takeProfit = spread.takeProfitAmount ?: 0L
            val reserve = OptionTakeProfitCalculator.reserve(takeProfit, row.figures.maxLoss)
            takeProfitTotal += takeProfit
            val pnl = spread.realizedPnl
            if (spread.isOpen || pnl == null) {
                reserved += reserve
                available += takeProfit - reserve
            } else {
                realizedTotal += pnl
                available += takeProfit + pnl
                lossBeyondReserve += (-pnl - reserve).coerceAtLeast(0L)
            }
        }
        val spent = transfers.filter { it.kind == OptionIncomeTransferKind.SPEND }.sumOf { it.amount }
        val boughtBack = transfers.filter { it.kind == OptionIncomeTransferKind.BUY_BACK }.sumOf { it.amount }
        val shareBase = available.coerceAtLeast(0L)
        val spendShare = BigDecimal.valueOf(shareBase)
            .multiply(BigDecimal.valueOf(spendBp.coerceIn(0L, 10_000L)))
            .movePointLeft(4)
            .setScale(0, RoundingMode.HALF_UP)
            .longValueExact()
        val buyBackShare = shareBase - spendShare
        return OptionIncomeAllocation(
            takeProfitTotal = takeProfitTotal,
            reserved = reserved,
            realizedTotal = realizedTotal,
            lossBeyondReserve = lossBeyondReserve,
            available = available,
            spendShare = spendShare,
            buyBackShare = buyBackShare,
            spent = spent,
            boughtBack = boughtBack,
            unallocated = available - spent - boughtBack,
            spendOwed = spendShare - spent,
            buyBackOwed = buyBackShare - boughtBack
        )
    }
}
