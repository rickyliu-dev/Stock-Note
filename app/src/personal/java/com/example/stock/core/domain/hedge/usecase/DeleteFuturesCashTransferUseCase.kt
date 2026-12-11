package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.repository.CoreCashTransferWriter
import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import javax.inject.Inject

/** 刪除一筆期貨出入金（卡 56 已確認 2）：核心那筆一起刪；核心那筆已不存在時不報錯 */
class DeleteFuturesCashTransferUseCase @Inject constructor(
    private val coreWriter: CoreCashTransferWriter,
    private val transferRepository: FuturesCashTransferRepository
) {

    suspend operator fun invoke(id: Long) {
        val transfer = transferRepository.getById(id) ?: return
        transfer.coreTransactionId?.let { coreWriter.delete(it) }
        transferRepository.delete(id)
    }
}
