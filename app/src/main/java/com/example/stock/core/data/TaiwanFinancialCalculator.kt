package com.example.stock.core.data

import com.example.stock.core.domain.model.TransactionType
import kotlin.math.floor
import com.example.stock.core.domain.FinancialCalculator
import com.example.stock.core.domain.model.MarketConstants

class TaiwanFinancialCalculator : FinancialCalculator {
    
    override fun calculateFee(
        subtotal: Double,
        feeRate: Double,
        discount: Double,
        minFee: Double
    ): Double {
        if (subtotal <= 0) return 0.0

        // 1. 原始手續費 = 成交金額 * 費率(%)
        val rawFeeValue = subtotal * (feeRate / 100.0)

        // 2. 直接計算折扣後手續費（保持浮點數精準度，最後再一起捨去）
        val discountedFeeValue = rawFeeValue * discount / 10.0

        // 3. 依國泰官方規範：元以下無條件捨去
        val finalCalculatedFee = floor(discountedFeeValue)

        // 4. 與最低手續費 (低收 1 元) 比較，取其大者
        return maxOf(minFee, finalCalculatedFee)
    }

    override fun calculateTax(subtotal: Double, isEtf: Boolean): Double {
        if (subtotal <= 0) return 0.0

        // 1. 取得對應稅率
        val rate = if (isEtf) {
            MarketConstants.Taiwan.ETF_TAX_RATE
        } else {
            MarketConstants.Taiwan.TRANSACTION_TAX_RATE
        }

        // 2. 元以下無條件捨去
        val calculatedTax = floor(subtotal * rate)

        // 3. 關鍵修正：若捨去後小於 1 元（即為 0.0），則強制以 1 元計收
        return if (calculatedTax < 1.0) 1.0 else calculatedTax
    }

    override fun isTaiwanEtf(symbol: String): Boolean {
        // 台灣 ETF 與權證 判斷邏輯：
        // 1. ETF: 00 開頭 (如 0050, 0056, 00878)
        // 2. 權證: 6 碼數字為主，或特定的權證代碼
        // 3. 2023/11 起權證證交稅降至 0.1%，與 ETF 相同
        val baseSymbol = symbol.substringBefore(".")
        val isEtf = (baseSymbol.startsWith("00") || baseSymbol.startsWith("01")) && baseSymbol.all { it.isDigit() }
        val isWarrant = baseSymbol.length == 6 && baseSymbol.any { it.isDigit() } // 簡單判定：6 碼通常是權證
        return isEtf || isWarrant
    }

    override fun calculateFinalTotal(
        type: TransactionType,
        subtotal: Double,
        fee: Double,
        tax: Double
    ): Double {
        return when (type) {
            TransactionType.BUY -> subtotal + fee              // 買入：成交金額 + 手續費
            TransactionType.SELL -> subtotal - fee - tax       // 賣出：成交金額 - 手續費 - 稅金
            TransactionType.DIVIDEND -> maxOf(0.0, subtotal - fee) // 現金股利：股利 - 手續費（如有）
            TransactionType.STOCK_DIVIDEND -> 0.0              // 股票股利：不涉及現金流
            TransactionType.DEPOSIT -> subtotal                // 入金：直接計入金額
            TransactionType.WITHDRAW -> subtotal               // 出金：直接計入金額
            TransactionType.ADJUSTMENT -> subtotal             // 調整：直接計入金額
            TransactionType.CAPITAL_REDUCTION -> maxOf(0.0, subtotal - fee) // 減資退現：退款 - 手續費
            TransactionType.SPLIT -> 0.0                       // 分割：不涉及現金流
        }
    }

    override fun calculateStockDividendShares(price: Double, shares: Double): Int {
        // 股票股利計算：(配股率 / 10) * 持有股數
        return floor((price / 10.0) * shares).toInt()
    }

    override fun calculateSplitShares(ratio: Double, beforeShares: Double): Int {
        return floor(ratio * beforeShares).toInt()
    }

    override fun calculateReductionShares(price: Double, beforeShares: Double): Int {
        // 台灣現金減資公式：減資後股數 = 減資前股數 * (1 - (每股退還現金 / 10))
        // 注意：這裡假設面額為 10 元
        val afterRatio = 1.0 - (price / 10.0)
        return floor(maxOf(0.0, afterRatio) * beforeShares).toInt()
    }
}
