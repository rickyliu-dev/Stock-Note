package com.example.stock.core.domain.asset

import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import kotlinx.datetime.LocalDate

/** 交易改動後，資產走勢要從哪天起重算（2026-12-18） */
object AssetStaleDates {

    /**
     * @param changed 同一個帳戶改動前後的交易（新增只有新的、刪除只有舊的、修改兩筆都放，改日期時新舊日期都算）
     * @param accountTransactions 這個帳戶的全部交易；只有改到「調整」時才需要，其他情況可以傳 null
     * @return 最早受影響的日期；沒有改動時為 null
     *
     * 一般交易只影響它那天以後的點。改到「第一次調整」（新增、刪除、改日期）時，
     * 調整前的現金算法會換一套（往前算、不低於 0），所以從帳戶第一筆交易那天起都要重算。
     */
    fun affectedFrom(changed: List<TransactionItem>, accountTransactions: List<TransactionItem>?): LocalDate? {
        val earliestChanged = changed.minOfOrNull { it.date } ?: return null
        val changedAdjustments = changed.filter { it.type == TransactionType.ADJUSTMENT }
        if (changedAdjustments.isEmpty() || accountTransactions == null) return earliestChanged

        val changedIds = changed.map { it.id }.toSet()
        val firstOtherAdjustment = accountTransactions
            .filter { it.type == TransactionType.ADJUSTMENT && it.id !in changedIds }
            .minOfOrNull { it.date }
        val touchesFirst = changedAdjustments.any { firstOtherAdjustment == null || it.date <= firstOtherAdjustment }
        if (!touchesFirst) return earliestChanged

        val accountStart = accountTransactions.minOfOrNull { it.date } ?: earliestChanged
        return minOf(accountStart, earliestChanged)
    }
}
