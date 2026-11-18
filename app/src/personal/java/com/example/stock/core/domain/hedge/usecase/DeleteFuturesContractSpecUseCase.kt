package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import com.example.stock.core.domain.hedge.repository.FuturesPositionRepository
import javax.inject.Inject

/**
 * 刪除契約設定。hedge.db 的表之間不建外鍵，所以刪除前在這裡檢查有沒有部位在用，有就拒絕。
 */
class DeleteFuturesContractSpecUseCase @Inject constructor(
    private val specRepository: FuturesContractSpecRepository,
    private val positionRepository: FuturesPositionRepository
) {

    /** @throws HedgeInputException 還有部位（含已平倉）使用這個契約 */
    suspend operator fun invoke(code: String) {
        val inUse = positionRepository.countByContract(code)
        if (inUse > 0) {
            throw HedgeInputException("還有 $inUse 筆部位使用「$code」，不能刪除")
        }
        specRepository.delete(code)
    }
}
