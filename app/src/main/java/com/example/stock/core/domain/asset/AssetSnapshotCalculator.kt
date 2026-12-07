package com.example.stock.core.domain.asset

import com.example.stock.core.domain.quote.StockQuote
import com.example.stock.core.domain.model.CostBasisMethod
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.GetStockInventoryUseCase
import kotlinx.datetime.LocalDate
import javax.inject.Inject

/**
 * 算出某一天 D 的資產快照（卡 A3）：只用 D 以前（含）的交易，配上 D 的收盤價。
 * 算法與首頁 `StockViewModel` 寫快照時相同：
 * - 總資產＝持股（股數 > 0）市值總和（未預扣）＋現金（帳戶有開現金管理才算）
 * - 投入本金＝總資產 − 累積損益（未實現＋已實現＋股息〔含息時〕）
 * - 帳戶有「調整」紀錄時，第一次調整之前的日子現金一律當 0（2026-12-04 使用者決定）：
 *   調整前 App 不知道實際餘額，算出來的現金（初始餘額＋記錄到的現金流）常是負的或沒有意義。
 *   首頁只算今天（在調整之後），不受影響。
 * - 賣光、總資產 0 也照樣回傳（走勢圖畫 0）
 */
class AssetSnapshotCalculator @Inject constructor(
    private val inventoryUseCase: GetStockInventoryUseCase
) {

    /** 交易代號在 D 當天持有的股數（股數 > 0 才算），用來決定要查哪些收盤 */
    fun heldSymbolsOn(date: LocalDate, transactions: List<TransactionItem>, method: CostBasisMethod): Set<String> =
        inventoryUseCase.calculateBase(transactions.filter { it.date <= date }, method)
            .inventoryMap.filterValues { it.shares > 0 }.keys

    /**
     * @param closes 交易代號 → D 的收盤價；沒有的代號用平均成本
     */
    fun snapshotOn(
        date: LocalDate,
        transactions: List<TransactionItem>,
        closes: Map<String, Double>,
        cashManagementEnabled: Boolean,
        initialBalance: Double,
        settings: SettingsRepository.TwSettings,
        method: CostBasisMethod,
        includeDividends: Boolean
    ): AssetSnapshotValues {
        val base = inventoryUseCase.calculateBase(transactions.filter { it.date <= date }, method)
        // 歷史收盤沒有漲跌：今日損益不用，只需要市值與未實現損益
        val quotes = closes.mapValues { (_, price) -> StockQuote(currentPrice = price, change = 0.0, changePercent = 0.0) }
        val result = inventoryUseCase.evaluate(base, quotes, settings)

        val firstAdjustment = transactions.filter { it.type == TransactionType.ADJUSTMENT }.minOfOrNull { it.date }
        val beforeFirstAdjustment = firstAdjustment != null && date < firstAdjustment
        val cash = if (cashManagementEnabled && !beforeFirstAdjustment) result.cashBalance(initialBalance) else 0.0
        val holdings = result.positions.values.filter { it.shares > 0 }.sumOf { it.marketValue }
        val totalAssets = holdings + cash

        val cumulativeProfit = result.portfolioUnrealizedProfit + result.totalRealizedProfit +
            (if (includeDividends) result.positions.values.sumOf { it.dividendAmount } else 0.0)
        return AssetSnapshotValues(
            totalAssets = totalAssets,
            cashBalance = cash,
            investedCapital = totalAssets - cumulativeProfit
        )
    }
}
