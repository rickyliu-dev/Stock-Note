package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.repository.MarginRecordRepository
import javax.inject.Inject
import kotlinx.datetime.LocalDate

/** 新增一筆維持率紀錄（權益數、原始保證金合計） */
class AddMarginRecordUseCase @Inject constructor(
    private val marginRecordRepository: MarginRecordRepository
) {

    /** @throws HedgeInputException 輸入不合法 */
    suspend operator fun invoke(date: LocalDate, equity: Long, originalMarginTotal: Long, note: String = ""): Long {
        if (equity < 0L) throw HedgeInputException("權益數不可以是負數")
        if (originalMarginTotal <= 0L) throw HedgeInputException("原始保證金合計要大於 0")
        return marginRecordRepository.add(
            MarginRecord(
                date = date,
                equity = equity,
                originalMarginTotal = originalMarginTotal,
                note = note.trim()
            )
        )
    }
}
