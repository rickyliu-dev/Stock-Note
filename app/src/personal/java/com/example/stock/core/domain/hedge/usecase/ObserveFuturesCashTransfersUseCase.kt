package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.FuturesCashTransferRow
import com.example.stock.core.domain.hedge.repository.CoreCashTransferWriter
import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** 期貨出入金清單（卡 56）：標示「核心交易已不存在」「帳戶已刪除」（已確認 2、8） */
class ObserveFuturesCashTransfersUseCase @Inject constructor(
    private val transferRepository: FuturesCashTransferRepository,
    private val spotHoldingsSource: SpotHoldingsSource,
    private val coreWriter: CoreCashTransferWriter
) {

    operator fun invoke(): Flow<List<FuturesCashTransferRow>> = combine(
        transferRepository.observeAll(),
        spotHoldingsSource.observeAccounts(),
        coreWriter.observeExistingTransactionIds()
    ) { transfers, accounts, existingIds ->
        val nameById = accounts.associate { it.id to it.name }
        transfers.map { transfer ->
            FuturesCashTransferRow(
                transfer = transfer,
                accountName = nameById[transfer.cashAccountId],
                // 空單取利全部進獎勵帳戶時本來就沒有核心那筆，不算「已不存在」
                isCoreTransactionMissing = transfer.coreTransactionId?.let { it !in existingIds } ?: (transfer.cashAmount > 0L)
            )
        }
    }
}
