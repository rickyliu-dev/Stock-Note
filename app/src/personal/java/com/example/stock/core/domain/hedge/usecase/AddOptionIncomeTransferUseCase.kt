package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/**
 * 記錄一筆收租錢的可花或撥捐款（卡 57）。
 * 買回現貨要用 [RecordOptionBuyBackUseCase]，才會同時寫進核心的現貨買進。
 *
 * 2026-12-16（Ricky）：可以勾「同時記期貨出金」，預設勾。勾了就先記一筆同日期、同金額的一般期貨出金，
 * 成功後再記這筆並記下出金的 id；這筆失敗時把剛記的出金刪掉，不留半筆。
 * 那筆出金只記在期貨出入金，不記進任何現金帳戶：錢他自己從期貨提領，在自己的記帳軟體轉帳。
 */
class AddOptionIncomeTransferUseCase @Inject constructor(
    private val repository: OptionIncomeTransferRepository,
    private val recordFuturesTransfer: RecordFuturesCashTransferUseCase,
    private val deleteFuturesTransfer: DeleteFuturesCashTransferUseCase
) {

    /**
     * @param withFuturesWithdrawal 要不要同時記一筆期貨出金
     */
    suspend operator fun invoke(transfer: OptionIncomeTransfer, withFuturesWithdrawal: Boolean = false): Long {
        if (transfer.kind == OptionIncomeTransferKind.BUY_BACK) {
            throw HedgeInputException("買回現貨請用「記錄買回」，會一起記成現貨買進")
        }
        if (transfer.amount <= 0L) throw HedgeInputException("金額要大於 0")
        if (!withFuturesWithdrawal) return repository.add(transfer.copy(futuresTransferId = null))

        val futuresId = recordFuturesTransfer.withdrawalOnly(
            date = transfer.date,
            amount = transfer.amount,
            note = futuresNote(transfer)
        )
        return try {
            repository.add(transfer.copy(futuresTransferId = futuresId))
        } catch (e: CancellationException) {
            deleteFuturesTransfer(futuresId)
            throw e
        } catch (e: Exception) {
            deleteFuturesTransfer(futuresId)
            throw HedgeInputException("記錄失敗，已取消那筆期貨出金：${e.message ?: e.javaClass.simpleName}")
        }
    }

    companion object {
        /** 期貨出金那筆的備註：標明是收租的哪一種，再接使用者的備註 */
        fun futuresNote(transfer: OptionIncomeTransfer): String {
            val label = when (transfer.kind) {
                OptionIncomeTransferKind.DONATE -> "收租撥捐款"
                else -> "收租可花"
            }
            val note = transfer.note.trim()
            return if (note.isEmpty()) label else "$label：$note"
        }
    }
}
