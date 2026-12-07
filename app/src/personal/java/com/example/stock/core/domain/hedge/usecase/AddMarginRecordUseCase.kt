package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.repository.MarginRecordRepository
import javax.inject.Inject
import kotlinx.datetime.LocalDate

/**
 * 輸入本週維持率（權益數、原始保證金合計）。
 * 雜項 25：不留歷史，存好之後刪掉其他舊紀錄，只保留這一筆（先存再刪，存失敗時舊的不動）。
 */
class AddMarginRecordUseCase @Inject constructor(
    private val marginRecordRepository: MarginRecordRepository
) {

    /** @throws HedgeInputException 輸入不合法 */
    suspend operator fun invoke(date: LocalDate, equity: Long, originalMarginTotal: Long, note: String = ""): Long {
        if (equity < 0L) throw HedgeInputException("權益數不可以是負數")
        if (originalMarginTotal <= 0L) throw HedgeInputException("原始保證金合計要大於 0")
        val id = marginRecordRepository.add(
            MarginRecord(
                date = date,
                equity = equity,
                originalMarginTotal = originalMarginTotal,
                note = note.trim()
            )
        )
        marginRecordRepository.deleteAllExcept(id)
        return id
    }
}
