package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import javax.inject.Inject

/** 修改契約設定（乘數、每口原始保證金） */
class UpdateFuturesContractSpecUseCase @Inject constructor(
    private val specRepository: FuturesContractSpecRepository
) {

    /** @throws HedgeInputException 輸入不合法 */
    suspend operator fun invoke(spec: FuturesContractSpec) {
        if (spec.code.isBlank()) throw HedgeInputException("契約代碼不可以空白")
        if (spec.multiplier <= 0L) throw HedgeInputException("契約乘數要大於 0")
        if (spec.originalMarginPerLot < 0L) throw HedgeInputException("每口原始保證金不可以是負數")
        // 期交所代碼：去掉空白、轉大寫；空白代表不自動抓
        specRepository.upsert(spec.copy(quoteCode = spec.quoteCode?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }))
    }
}
