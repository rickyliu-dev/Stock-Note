package com.example.stock.core.domain

import com.example.stock.core.domain.model.TransactionType

/**
 * 負責處理各種交易相關的財務計算
 */
interface FinancialCalculator {
    /**
     * 計算台股手續費：
     * 1. 原始手續費 = subtotal * feeRate / 100 (無條件進位)
     * 2. 折扣後手續費 = 原始手續費 * discount / 10 (無條件進位)
     * 3. 取大值 (折扣後手續費, 最低手續費)
     */
    fun calculateFee(
        subtotal: Double,
        feeRate: Double,
        discount: Double,
        minFee: Double
    ): Double

    fun calculateTax(
        subtotal: Double,
        isEtf: Boolean = false
    ): Double

    fun calculateFinalTotal(
        type: TransactionType,
        subtotal: Double,
        fee: Double,
        tax: Double
    ): Double

    fun calculateStockDividendShares(price: Double, shares: Double): Int

    /**
     * 判斷是否為台灣 ETF
     * 規則：通常為 00 開頭的 4-6 位數字
     */
    fun isTaiwanEtf(symbol: String): Boolean

    /**
     * 計算分割後的總股數：
     * 分割比例 * 分割前股數
     */
    fun calculateSplitShares(ratio: Double, beforeShares: Double): Int

    /**
     * 計算減資後的總股數：
     * 如果是現金減資，price 為退還金額 (每股)，減資比例 = price / 10
     * 減資後股數 = beforeShares * (1 - price / 10)
     */
    fun calculateReductionShares(price: Double, beforeShares: Double): Int
}
