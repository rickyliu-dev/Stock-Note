package com.example.stock.core.domain.dataimport

/**
 * 預覽畫面上，這批出現的某個代號「匯入後」的結果（卡 2a），讓使用者和舊 App 逐項對照。
 * 計算方式與首頁相同（GetStockInventoryUseCase），包含目標帳戶既有的交易。
 *
 * @param importedCount 這次要匯入的這檔交易筆數
 */
data class ImportSymbolSummary(
    val symbol: String,
    val name: String,
    val importedCount: Int,
    val shares: Double,
    val totalCost: Double,
    val avgCost: Double,
    val realizedProfit: Double,
    val dividendAmount: Double
)
