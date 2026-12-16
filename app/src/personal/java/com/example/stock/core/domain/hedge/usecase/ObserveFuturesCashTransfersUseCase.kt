package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.FuturesCashTransferRow
import com.example.stock.core.domain.hedge.repository.CoreCashTransferWriter
import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import com.example.stock.core.domain.hedge.repository.SpotHoldingsSource
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** 期貨出入金清單（卡 56）：標示「核心交易已不存在」「帳戶已刪除」（已確認 2、8），以及連動收租可花／撥捐款的出金（2026-12-16） */
class ObserveFuturesCashTransfersUseCase @Inject constructor(
    private val transferRepository: FuturesCashTransferRepository,
    private val spotHoldingsSource: SpotHoldingsSource,
    private val coreWriter: CoreCashTransferWriter,
    private val optionTransferRepository: OptionIncomeTransferRepository
) {

    operator fun invoke(): Flow<List<FuturesCashTransferRow>> = combine(
        transferRepository.observeAll(),
        spotHoldingsSource.observeAccounts(),
        coreWriter.observeExistingTransactionIds(),
        optionTransferRepository.observeAll()
    ) { transfers, accounts, existingIds, optionTransfers ->
        val nameById = accounts.associate { it.id to it.name }
        val linkedKind = optionTransfers
            .mapNotNull { option -> option.futuresTransferId?.let { it to option.kind } }
            .toMap()
        transfers.map { transfer ->
            FuturesCashTransferRow(
                transfer = transfer,
                accountName = nameById[transfer.cashAccountId],
                // 空單取利全部進獎勵帳戶時本來就沒有核心那筆，不算「已不存在」
                isCoreTransactionMissing = transfer.coreTransactionId?.let { it !in existingIds } ?: (transfer.cashAmount > 0L),
                linkedOptionKind = linkedKind[transfer.id]
            )
        }
    }
}
