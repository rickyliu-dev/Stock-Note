package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.repository.CoreSpotBuyWriter
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import javax.inject.Inject

/**
 * 刪除一筆收租的可花／買回／撥捐款紀錄（卡 57）：買回的話核心那筆現貨買進一起刪；核心那筆已不存在時不報錯。
 * 有連動期貨出金（2026-12-16）時，那筆出金（和現金帳戶那筆入金）也一起刪。
 */
class DeleteOptionIncomeTransferUseCase @Inject constructor(
    private val coreWriter: CoreSpotBuyWriter,
    private val transferRepository: OptionIncomeTransferRepository,
    private val deleteFuturesTransfer: DeleteFuturesCashTransferUseCase
) {

    suspend operator fun invoke(id: Long) {
        val transfer = transferRepository.getById(id) ?: return
        transfer.coreTransactionId?.let { coreWriter.delete(it) }
        // 先刪這筆，刪出金時就不會再回頭找到它
        transferRepository.delete(id)
        transfer.futuresTransferId?.let { deleteFuturesTransfer(it) }
    }
}
