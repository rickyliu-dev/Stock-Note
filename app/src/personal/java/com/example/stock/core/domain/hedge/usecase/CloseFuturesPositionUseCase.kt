package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.FuturesPositionSplitter
import com.example.stock.core.domain.hedge.calc.FuturesPositionValidator
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.FuturesPositionRepository
import javax.inject.Inject
import kotlinx.datetime.LocalDate

/**
 * 平倉：全部平倉直接更新那一列；部分平倉把一列拆成「已平倉」與「剩下」兩列，
 * 由 Repository 在同一個資料庫 transaction 內完成。
 */
class CloseFuturesPositionUseCase @Inject constructor(
    private val positionRepository: FuturesPositionRepository
) {

    /** @throws HedgeInputException 輸入不合法、部位不存在或已經平倉 */
    suspend operator fun invoke(
        positionId: Long,
        closeLots: Long,
        closeDate: LocalDate,
        closePriceTimes100: Long,
        closeFeeAndTax: Long
    ) {
        val position = positionRepository.getById(positionId)
            ?: throw HedgeInputException("找不到這筆部位")
        if (!position.isOpen) throw HedgeInputException("這筆部位已經平倉")

        FuturesPositionValidator.validateClose(position, closeLots, closeDate, closePriceTimes100, closeFeeAndTax)

        val split = FuturesPositionSplitter.close(position, closeLots, closeDate, closePriceTimes100, closeFeeAndTax)
        val remaining = split.remaining
        if (remaining == null) {
            positionRepository.update(split.closed)
        } else {
            positionRepository.splitClose(split.closed, remaining)
        }
    }
}
