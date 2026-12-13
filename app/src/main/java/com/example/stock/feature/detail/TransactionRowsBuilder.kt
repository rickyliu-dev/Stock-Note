package com.example.stock.feature.detail

import com.example.stock.core.domain.lot.OpenLot
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType

/**
 * 詳情頁交易清單的一列
 * @param holding 庫存模式下這筆買入還在手上的部分 (剩餘股數與成本)；累積模式為 null
 */
data class TransactionRow(
    val transaction: TransactionItem,
    val holding: OpenLot? = null
)

/**
 * 決定詳情頁要列哪些交易
 * - 累積損益模式：全部紀錄照原本順序列出
 * - 庫存損益模式：像券商庫存明細，只列還在手上的買入 (依沖銷方式扣過賣出)，賣出、已全數賣出的買入與其他紀錄都不列
 */
object TransactionRowsBuilder {
    fun build(
        transactions: List<TransactionItem>,
        openLots: List<OpenLot>,
        inventoryMode: Boolean
    ): List<TransactionRow> {
        if (!inventoryMode) return transactions.map { TransactionRow(it) }

        val lotsByBuyId = openLots.associateBy { it.buyId }
        return transactions.mapNotNull { tx ->
            val lot = lotsByBuyId[tx.id]
            if (tx.type == TransactionType.BUY && lot != null && lot.shares > 1e-9) {
                TransactionRow(tx, lot)
            } else {
                null
            }
        }
    }
}
