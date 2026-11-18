package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.FuturesPositionValidator
import com.example.stock.core.domain.hedge.model.FuturesPosition
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.FuturesContractSpecRepository
import com.example.stock.core.domain.hedge.repository.FuturesPositionRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** 修改一筆期貨部位（未平倉或已平倉都可以改），含輸入驗證 */
class UpdateFuturesPositionUseCase @Inject constructor(
    private val positionRepository: FuturesPositionRepository,
    private val specRepository: FuturesContractSpecRepository
) {

    /** @throws HedgeInputException 輸入不合法 */
    suspend operator fun invoke(position: FuturesPosition) {
        FuturesPositionValidator.validate(position)
        if (specRepository.observeAll().first().none { it.code == position.contractCode }) {
            throw HedgeInputException("找不到契約「${position.contractCode}」的設定")
        }
        positionRepository.update(position)
    }
}
