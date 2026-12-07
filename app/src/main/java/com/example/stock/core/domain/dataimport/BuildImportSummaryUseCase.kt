package com.example.stock.core.domain.dataimport

import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.GetStockInventoryUseCase
import javax.inject.Inject

/**
 * 算出預覽用的「匯入後」每檔結果（卡 2a）：目標帳戶既有交易 ＋ 這次要匯入的交易，
 * 用和首頁相同的 GetStockInventoryUseCase 計算持股、平均成本、已實現損益、累計股息。
 */
class BuildImportSummaryUseCase @Inject constructor(
    private val getStockInventoryUseCase: GetStockInventoryUseCase
) {

    operator fun invoke(
        existing: List<TransactionItem>,
        toImport: List<TransactionItem>,
        method: CostBasisMethod
    ): List<ImportSymbolSummary> {
        val symbols = toImport.map { it.symbol }.filter { it.isNotBlank() }.distinct()
        if (symbols.isEmpty()) return emptyList()

        // 要匯入的交易還沒有 id：給它們排在既有交易之後、依檔案順序的暫時 id，
        // 這樣同一天的交易排序會和真的寫入之後相同
        val firstId = (existing.maxOfOrNull { it.id } ?: 0L) + 1L
        val provisional = toImport.mapIndexed { index, item -> item.copy(id = firstId + index) }

        val positions = getStockInventoryUseCase(existing + provisional, method = method).positions
        return symbols.map { symbol ->
            val position = positions[symbol]
            ImportSymbolSummary(
                symbol = symbol,
                name = position?.name ?: toImport.first { it.symbol == symbol }.name,
                importedCount = toImport.count { it.symbol == symbol },
                shares = position?.shares ?: 0.0,
                totalCost = position?.totalCost ?: 0.0,
                avgCost = position?.avgCost ?: 0.0,
                realizedProfit = position?.realizedProfit ?: 0.0,
                dividendAmount = position?.dividendAmount ?: 0.0
            )
        }
    }
}
