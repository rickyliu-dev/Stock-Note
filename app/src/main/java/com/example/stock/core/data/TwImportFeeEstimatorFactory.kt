package com.example.stock.core.data

import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.dataimport.ImportFeeEstimator
import com.example.stock.core.domain.dataimport.ImportFeeEstimatorFactory
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import com.example.stock.core.domain.FinancialCalculator
import com.example.stock.core.domain.model.MarketConstants

/**
 * 用目前的台股設定（手續費率、折扣、最低手續費）與 FinancialCalculator 補算手續費與證交稅（卡 2a）。
 * 算法和新增交易、首頁的預扣估算相同。
 */
class TwImportFeeEstimatorFactory @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val financialCalculator: FinancialCalculator
) : ImportFeeEstimatorFactory {

    override suspend fun current(): ImportFeeEstimator {
        val settings = settingsRepository.twSettingsFlow.first()
        val feeRate = settings.feeRate.toDoubleOrNull() ?: MarketConstants.Taiwan.DEFAULT_FEE_RATE.toDouble()
        val discount = settings.discount.toDoubleOrNull() ?: MarketConstants.Taiwan.DISCOUNT.toDouble()
        val minFee = settings.minFee.toDoubleOrNull() ?: MarketConstants.Taiwan.DEFAULT_MIN_FEE.toDouble()

        return object : ImportFeeEstimator {
            override fun estimateFee(subtotal: Double): Double =
                financialCalculator.calculateFee(subtotal, feeRate, discount, minFee)

            override fun estimateTax(symbol: String, subtotal: Double): Double =
                financialCalculator.calculateTax(subtotal, financialCalculator.isTaiwanEtf(symbol))
        }
    }
}
