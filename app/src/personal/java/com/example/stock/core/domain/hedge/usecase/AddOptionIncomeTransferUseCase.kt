package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import javax.inject.Inject

/** 記錄一筆收租可用資金的可花、買回現貨或捐款（卡 57）。只記錄，不寫核心帳戶 */
class AddOptionIncomeTransferUseCase @Inject constructor(
    private val repository: OptionIncomeTransferRepository
) {

    suspend operator fun invoke(transfer: OptionIncomeTransfer): Long {
        if (transfer.amount <= 0L) throw HedgeInputException("金額要大於 0")
        return repository.add(transfer)
    }
}
