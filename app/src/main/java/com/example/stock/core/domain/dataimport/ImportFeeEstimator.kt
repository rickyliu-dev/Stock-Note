package com.example.stock.core.domain.dataimport

/**
 * CSV 沒填手續費、證交稅時，依目前的台股設定補算（卡 2a）。
 * 實作在 data 層（TwImportFeeEstimatorFactory），測試時可以換成固定的數字。
 */
interface ImportFeeEstimator {
    fun estimateFee(subtotal: Double): Double
    fun estimateTax(symbol: String, subtotal: Double): Double
}
