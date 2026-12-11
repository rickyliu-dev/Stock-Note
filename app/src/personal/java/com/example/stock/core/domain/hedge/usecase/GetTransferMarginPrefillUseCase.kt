package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.TransferMarginPrefill
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.MarginPrefill
import com.example.stock.core.domain.hedge.repository.MarginRecordRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.first
import kotlinx.datetime.LocalDate

/** 記錄出入金後「同時更新維持率紀錄？」的預設值（卡 56 已確認 7）；沒有維持率紀錄時 null（不跳） */
class GetTransferMarginPrefillUseCase @Inject constructor(
    private val marginRecordRepository: MarginRecordRepository
) {

    suspend operator fun invoke(direction: FuturesCashTransferDirection, amount: Long, date: LocalDate): MarginPrefill? =
        TransferMarginPrefill.prefill(marginRecordRepository.observeAll().first().firstOrNull(), direction, amount, date)
}
