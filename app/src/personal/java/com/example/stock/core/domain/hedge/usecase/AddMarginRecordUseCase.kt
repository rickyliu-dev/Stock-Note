package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.MarginRecord
import com.example.stock.core.domain.hedge.repository.MarginRecordRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate

/**
 * 輸入本週維持率（權益總值、原始保證金合計）。
 * 雜項 25：不留歷史，存好之後刪掉其他舊紀錄，只保留這一筆（先存再刪，存失敗時舊的不動）。
 * 2026-12-17：同時存下當下 App 算的期貨累計損益與淨入金，週檢視頁用來估算之後的維持率（只當參考）。
 * 2026-12-18：也存下當下還開著的收租價差 id，這些已經算在輸入的權益總值裡，之後平倉不再重複加。
 */
class AddMarginRecordUseCase @Inject constructor(
    private val marginRecordRepository: MarginRecordRepository,
    private val observeEquityDrivers: ObserveFuturesEquityDriversUseCase
) {

    /** @throws HedgeInputException 輸入不合法 */
    suspend operator fun invoke(date: LocalDate, equity: Long, originalMarginTotal: Long, note: String = ""): Long {
        if (equity < 0L) throw HedgeInputException("權益總值不可以是負數")
        if (originalMarginTotal <= 0L) throw HedgeInputException("原始保證金合計要大於 0")
        val drivers = observeEquityDrivers().first()
        val id = marginRecordRepository.add(
            MarginRecord(
                date = date,
                equity = equity,
                originalMarginTotal = originalMarginTotal,
                note = note.trim(),
                // 算不出累計損益時兩個都不存，之後就不估算（不能只存一半）
                futuresPnlAtRecord = drivers.totalPnl,
                netTransfersAtRecord = drivers.totalPnl?.let { drivers.netTransfers },
                openSpreadIdsAtRecord = drivers.totalPnl?.let {
                    drivers.spreads.filter { it.isOpen }.map { it.id }.toSet()
                }
            )
        )
        marginRecordRepository.deleteAllExcept(id)
        return id
    }
}
