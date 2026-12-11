package com.example.stock.core.domain.hedge.calc

import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.MarginPrefill
import com.example.stock.core.domain.hedge.model.MarginRecord
import kotlinx.datetime.LocalDate

/**
 * 記錄出入金後「同時更新維持率紀錄？」的預設值（卡 56 已確認 7）：
 * 權益數 = 原本 − 出金金額／＋ 入金金額（不低於 0）；原始保證金合計照舊；日期 = 出入金日期。
 * 沒有維持率紀錄時 null（不跳對話框）。
 */
object TransferMarginPrefill {

    fun prefill(
        latest: MarginRecord?,
        direction: FuturesCashTransferDirection,
        amount: Long,
        date: LocalDate
    ): MarginPrefill? {
        if (latest == null) return null
        val equity = when (direction) {
            FuturesCashTransferDirection.WITHDRAW -> latest.equity - amount
            FuturesCashTransferDirection.DEPOSIT -> latest.equity + amount
        }
        return MarginPrefill(date = date, equity = maxOf(0L, equity), originalMarginTotal = latest.originalMarginTotal)
    }
}
