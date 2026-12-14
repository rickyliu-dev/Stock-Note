package com.example.stock.core.data.hedge

import com.example.stock.core.domain.FinancialCalculator
import com.example.stock.core.domain.hedge.calc.OptionBuyBackCalculator
import com.example.stock.core.domain.hedge.repository.CoreSpotBuyWriter
import com.example.stock.core.domain.model.MarketConstants
import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.model.TransactionType
import com.example.stock.core.domain.repository.SettingsRepository
import com.example.stock.core.domain.repository.TransactionRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.datetime.LocalDate

/**
 * 包住核心既有的 [TransactionRepository]，把收租買回寫成核心帳戶的一筆現貨買進（卡 57）。核心不改。
 * 欄位和使用者在核心手動新增買進時一樣（AddTransactionViewModel）；手續費估算和 TwImportFeeEstimatorFactory 相同，
 * 用目前的台股設定（手續費率、折扣、最低手續費）與 [FinancialCalculator]。
 */
@Singleton
class CoreSpotBuyWriterImpl @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val settingsRepository: SettingsRepository,
    private val financialCalculator: FinancialCalculator
) : CoreSpotBuyWriter {

    override suspend fun estimateFee(symbol: String, priceTimes100: Long, shares: Long): Long {
        if (priceTimes100 <= 0L || shares <= 0L) return 0L
        val settings = settingsRepository.twSettingsFlow.first()
        val feeRate = settings.feeRate.toDoubleOrNull() ?: MarketConstants.Taiwan.DEFAULT_FEE_RATE.toDouble()
        val discount = settings.discount.toDoubleOrNull() ?: MarketConstants.Taiwan.DISCOUNT.toDouble()
        val minFee = settings.minFee.toDoubleOrNull() ?: MarketConstants.Taiwan.DEFAULT_MIN_FEE.toDouble()
        val subtotal = OptionBuyBackCalculator.subtotal(priceTimes100, shares).toDouble()
        return financialCalculator.calculateFee(subtotal, feeRate, discount, minFee).roundToLong()
    }

    override suspend fun insert(
        accountId: Long,
        date: LocalDate,
        symbol: String,
        name: String,
        priceTimes100: Long,
        shares: Long,
        fee: Long,
        total: Long,
        note: String
    ): Long = transactionRepository.insert(
        TransactionItem(
            id = 0L,
            accountId = accountId,
            type = TransactionType.BUY,
            symbol = symbol,
            name = name,
            price = priceTimes100 / 100.0,
            shares = shares.toInt(),
            date = date,
            fee = fee.toDouble(),
            tax = 0.0,
            note = note,
            dividend = 0.0,
            total = total.toDouble(),
            participatingShares = 0
        )
    )

    override suspend fun delete(coreTransactionId: Long) {
        transactionRepository.deleteTransactionById(coreTransactionId)
    }

    override fun observeExistingTransactionIds(): Flow<Set<Long>> =
        transactionRepository.transactionsDesc.map { list -> list.map { it.id }.toSet() }
}
