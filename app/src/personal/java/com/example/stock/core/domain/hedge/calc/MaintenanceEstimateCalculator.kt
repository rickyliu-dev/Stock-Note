package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.FuturesEquityDrivers
import com.example.stock.core.domain.hedge.model.FuturesPositionValuation
import com.example.stock.core.domain.hedge.model.HedgeRules
import com.example.stock.core.domain.hedge.model.MaintenanceEstimate
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.model.OptionSpread

/**
 * 估算維持率（2026-12-17，只當參考，不影響可出金與參考動作）：
 *
 * 估算權益總值 = 輸入的權益總值 + (現在的累計損益 − 已算在輸入數字裡的價差損益 − 輸入時的累計損益) + (現在的淨入金 − 輸入時的淨入金)
 * 估算維持率 = 估算權益總值 ÷ 原始保證金合計 × 100
 *
 * 累計損益 = Σ 期貨部位損益（未平倉用現價算未實現、不含手續費；已平倉用已實現）＋ Σ 已平倉收租價差的已實現損益。
 * 未平倉的收租價差不抓報價，不算在裡面；手續費、稅在平倉時才扣，所以和期貨商的數字會有落差，每週輸入一次就校正回來。
 *
 * 2026-12-18：輸入時還開著的收租價差，權利金和當下市值已經在期貨商的權益總值裡。
 * 它們之後平倉時不再加已實現損益（不然會重複算），等下次輸入新數字自然校正；輸入之後才開的價差照常全額算。
 */
object MaintenanceEstimateCalculator {

    /**
     * 期貨累計損益。找不到契約設定的已平倉部位不算（以前的紀錄不影響現在權益數的變化）；
     * 未平倉部位有一筆算不出損益就整個 null（不能少算）。
     */
    fun totalPnl(valuations: List<FuturesPositionValuation>, spreads: List<OptionSpread>): Long? {
        var total = 0L
        for (valuation in valuations) {
            val profit = valuation.profit
            if (profit == null) {
                if (valuation.position.isOpen) return null
                continue
            }
            total += profit
        }
        total += spreads.filter { !it.isOpen }.sumOf { it.realizedPnl ?: 0L }
        return total
    }

    /** 期貨淨入金：入金 − 出金（出金金額含空單取利獎勵，整筆都離開期貨帳戶） */
    fun netTransfers(transfers: List<FuturesCashTransfer>): Long =
        transfers.sumOf {
            when (it.direction) {
                FuturesCashTransferDirection.DEPOSIT -> it.amount
                FuturesCashTransferDirection.WITHDRAW -> -it.amount
            }
        }

    /**
     * 已經算在輸入數字裡、現在又平倉了的收租價差：輸入時還開著，現在已平倉。
     * 紀錄有存 id（v28）就照 id；舊紀錄沒有，就用日期推斷：輸入日當天或之前開、輸入日之後才平倉。
     * （同一天開或平的價差，舊紀錄分不出是在輸入前還是後，所以 v28 起改存 id。）
     */
    fun spreadsAlreadyInRecord(record: MarginRecord, spreads: List<OptionSpread>): List<OptionSpread> {
        val ids = record.openSpreadIdsAtRecord
        return spreads.filter { spread ->
            val closeDate = spread.closeDate ?: return@filter false
            if (ids != null) {
                spread.id in ids
            } else {
                spread.openDate <= record.date && closeDate > record.date
            }
        }
    }

    /**
     * @param currentOriginalMarginTotal 目前部位的 Σ 口數 × 每口原始保證金；null 時用紀錄上的原始保證金合計
     * @return 紀錄沒有輸入時的快照（舊紀錄）、或現在算不出累計損益時 null
     */
    fun estimate(
        record: MarginRecord,
        drivers: FuturesEquityDrivers,
        currentOriginalMarginTotal: Long?,
        rules: HedgeRules
    ): MaintenanceEstimate? {
        val pnlAtRecord = record.futuresPnlAtRecord ?: return null
        val transfersAtRecord = record.netTransfersAtRecord ?: return null
        val pnlNow = drivers.totalPnl ?: return null
        val alreadyIn = spreadsAlreadyInRecord(record, drivers.spreads).sumOf { it.realizedPnl ?: 0L }
        val pnlChange = pnlNow - alreadyIn - pnlAtRecord
        val transferChange = drivers.netTransfers - transfersAtRecord
        val equity = record.equity + pnlChange + transferChange
        val originalMargin = currentOriginalMarginTotal ?: record.originalMarginTotal
        return MaintenanceEstimate(
            equity = equity,
            originalMarginTotal = originalMargin,
            pnlChange = pnlChange,
            netTransferChange = transferChange,
            excludedSpreadPnl = alreadyIn,
            maintenance = MaintenanceEvaluator.evaluate(equity, originalMargin, rules)
        )
    }
}
