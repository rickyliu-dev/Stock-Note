package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import javax.inject.Inject

/**
 * 記錄一筆收租錢的可花或捐款（卡 57）。只記錄，不寫核心帳戶。
 * 買回現貨要用 [RecordOptionBuyBackUseCase]，才會同時寫進核心的現貨買進。
 */
class AddOptionIncomeTransferUseCase @Inject constructor(
    private val repository: OptionIncomeTransferRepository
) {

    suspend operator fun invoke(transfer: OptionIncomeTransfer): Long {
        if (transfer.kind == OptionIncomeTransferKind.BUY_BACK) {
            throw HedgeInputException("買回現貨請用「記錄買回」，會一起記成現貨買進")
        }
        if (transfer.amount <= 0L) throw HedgeInputException("金額要大於 0")
        return repository.add(transfer)
    }
}
