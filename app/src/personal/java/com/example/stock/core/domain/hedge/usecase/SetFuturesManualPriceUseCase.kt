package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.SettlementDateCalculator
import com.example.stock.core.domain.hedge.model.FuturesManualPrice
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.FuturesManualPriceRepository
import com.example.stock.core.domain.hedge.repository.HedgeClock
import javax.inject.Inject

/** 寫入或清除某個「契約＋月份」的手動現價 */
class SetFuturesManualPriceUseCase @Inject constructor(
    private val manualPriceRepository: FuturesManualPriceRepository,
    private val clock: HedgeClock
) {

    /**
     * @param priceTimes100 手動現價（×100）；null 代表清除，改回用概估或進場價
     * @throws HedgeInputException 輸入不合法
     */
    suspend operator fun invoke(contractCode: String, contractMonth: String, priceTimes100: Long?) {
        if (priceTimes100 == null) {
            manualPriceRepository.delete(contractCode, contractMonth)
            return
        }
        if (contractCode.isBlank()) throw HedgeInputException("請選擇契約")
        if (!SettlementDateCalculator.isValidContractMonth(contractMonth)) {
            throw HedgeInputException("契約月份格式要是 yyyyMM，例如 202612")
        }
        if (priceTimes100 <= 0L) throw HedgeInputException("現價要大於 0")

        manualPriceRepository.upsert(
            FuturesManualPrice(
                contractCode = contractCode,
                contractMonth = contractMonth,
                priceTimes100 = priceTimes100,
                updatedAt = clock.now()
            )
        )
    }
}
