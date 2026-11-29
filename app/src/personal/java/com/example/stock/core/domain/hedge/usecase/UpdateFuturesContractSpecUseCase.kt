package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.FuturesContractSpec
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** 修改契約設定（乘數、每口原始保證金、期交所代碼、是否自動更新原始保證金） */
class UpdateFuturesContractSpecUseCase @Inject constructor(
    private val specRepository: FuturesContractSpecRepository
) {

    /** @throws HedgeInputException 輸入不合法 */
    suspend operator fun invoke(spec: FuturesContractSpec) {
        if (spec.code.isBlank()) throw HedgeInputException("契約代碼不可以空白")
        if (spec.multiplier <= 0L) throw HedgeInputException("契約乘數要大於 0")
        if (spec.originalMarginPerLot < 0L) throw HedgeInputException("每口原始保證金不可以是負數")
        if (spec.feePerLot < 0L) throw HedgeInputException("每口手續費不可以是負數")
        if (spec.taxRatePpm < 0L) throw HedgeInputException("期交稅率不可以是負數")
        // 卡 30：手動改了原始保證金就標成手動（公告日期清掉）；沒改數字時保留原本的公告日期
        val current = specRepository.observeAll().first().firstOrNull { it.code == spec.code }
        val marginDate = if (current != null && current.originalMarginPerLot == spec.originalMarginPerLot) current.marginDate else null
        // 期交所代碼：去掉空白、轉大寫；空白代表不自動抓
        specRepository.upsert(
            spec.copy(
                quoteCode = spec.quoteCode?.trim()?.uppercase()?.takeIf { it.isNotEmpty() },
                marginDate = marginDate
            )
        )
    }
}
