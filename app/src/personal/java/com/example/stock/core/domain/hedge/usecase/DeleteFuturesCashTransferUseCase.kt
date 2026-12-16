package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.repository.CoreCashTransferWriter
import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import javax.inject.Inject

/**
 * 刪除一筆期貨出入金（卡 56 已確認 2）：核心那筆一起刪；核心那筆已不存在時不報錯。
 * 這筆是收租可花／撥捐款連動的出金時（2026-12-16），收租那筆也一起刪。
 */
class DeleteFuturesCashTransferUseCase @Inject constructor(
    private val coreWriter: CoreCashTransferWriter,
    private val transferRepository: FuturesCashTransferRepository,
    private val optionTransferRepository: OptionIncomeTransferRepository
) {

    suspend operator fun invoke(id: Long) {
        val transfer = transferRepository.getById(id) ?: return
        transfer.coreTransactionId?.let { coreWriter.delete(it) }
        transferRepository.delete(id)
        optionTransferRepository.getByFuturesTransferId(id).forEach { optionTransferRepository.delete(it.id) }
    }
}
