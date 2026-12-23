package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.MarginRecord

/**
 * 輸入維持率之後的期貨出入金（2026-12-23 Ricky：實際出金不是估算，記了就直接改維持率，不用再確認）。
 *
 * 現在的權益總值 = 輸入的權益總值 + 輸入後的入金 − 輸入後的出金。用推算的、不另外寫維持率紀錄，
 * 所以那筆出入金之後修改或刪除，維持率會自己跟著變回來。
 */
object MarginTransferCalculator {

    /** 期貨淨入金：入金 − 出金（出金金額含空單取利獎勵，整筆都離開期貨帳戶） */
    fun net(transfers: List<FuturesCashTransfer>): Long =
        transfers.sumOf {
            when (it.direction) {
                FuturesCashTransferDirection.DEPOSIT -> it.amount
                FuturesCashTransferDirection.WITHDRAW -> -it.amount
            }
        }

    /**
     * 還沒算在輸入數字裡的淨入金（元，出金是負數）。
     *
     * - 有存 id（v37）：只算輸入之後才記的；日期比輸入日期早的是補記，期貨商的數字早就扣過了，不算。
     * - v23～v36 的紀錄：現在的淨入金 − 輸入時的淨入金。分不出補記的，下次輸入維持率就校正。
     * - 更舊的紀錄什麼都沒存：只算日期在輸入日期之後的，同一天的分不出先後，不算。
     */
    fun changeSince(record: MarginRecord, transfers: List<FuturesCashTransfer>): Long {
        val ids = record.transferIdsAtRecord
        val netAtRecord = record.netTransfersAtRecord
        return when {
            ids != null -> net(transfers.filter { it.id !in ids && it.date >= record.date })
            netAtRecord != null -> net(transfers) - netAtRecord
            else -> net(transfers.filter { it.date > record.date })
        }
    }
}
