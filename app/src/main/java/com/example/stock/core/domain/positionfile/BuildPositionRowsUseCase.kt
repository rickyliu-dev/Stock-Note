package com.example.stock.core.domain.positionfile

import com.example.stock.core.domain.GetStockInventoryUseCase
import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.TransactionItem
import javax.inject.Inject

/**
 * 一個帳戶的交易 → 部位檔的內容。股數、平均成本、剩下哪幾筆買入都用核心的 [GetStockInventoryUseCase]，
 * 沖銷方式也照設定，所以現沖、配股、減資之後的數字和首頁一樣。
 */
class BuildPositionRowsUseCase @Inject constructor(
    private val getStockInventoryUseCase: GetStockInventoryUseCase
) {

    operator fun invoke(accountTransactions: List<TransactionItem>, method: CostBasisMethod): List<PositionFileRow> {
        val dateById = accountTransactions.associate { it.id to it.date }
        return getStockInventoryUseCase(accountTransactions, method = method).positions.values
            .filter { it.shares > 0 }
            .map { position ->
                PositionFileRow(
                    symbol = position.symbol,
                    name = position.name,
                    shares = position.shares,
                    avgCost = position.avgCost,
                    buyDates = position.openLots.mapNotNull { dateById[it.buyId] }.distinct().sorted()
                )
            }
            .sortedBy { it.symbol }
    }
}
