package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.repository.CoreSpotBuyWriter
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import javax.inject.Inject

/** 刪除一筆收租的可花／買回／捐款紀錄（卡 57）：買回的話核心那筆現貨買進一起刪；核心那筆已不存在時不報錯 */
class DeleteOptionIncomeTransferUseCase @Inject constructor(
    private val coreWriter: CoreSpotBuyWriter,
    private val transferRepository: OptionIncomeTransferRepository
) {

    suspend operator fun invoke(id: Long) {
        val transfer = transferRepository.getById(id) ?: return
        transfer.coreTransactionId?.let { coreWriter.delete(it) }
        transferRepository.delete(id)
    }
}
