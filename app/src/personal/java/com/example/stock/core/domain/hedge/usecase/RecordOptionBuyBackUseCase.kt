package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.datetime.LocalDate

/**
 * 記錄一筆收租買回（卡 57）。
 *
 * 2026-12-17（Ricky）：不再寫核心的現貨買進。改成先記一筆一般期貨出金（不是空單取利出金），
 * 全額進他選的現金帳戶（和一般期貨出金一樣成對寫進那個現金帳戶），成功後再記這筆買回並記下出金的 id；
 * 這筆失敗時把剛記的出金刪掉，不留半筆。買回欠額照這筆金額扣。股票他自己到交易紀錄照平常記。
 *
 * 2026-12-22（Ricky）：和記錄可花一樣可以不勾「同時記期貨出金」。不勾時只記這筆買回（買回欠額照扣），
 * 不記期貨出金、不寫現金帳戶，也不用選帳戶：期貨的錢和現金他當成同一個池子，常常只記不搬錢。
 *
 * 舊的買回紀錄（2026-12-14～12-16 記的）連著核心那筆現貨買進（coreTransactionId），刪除時照舊一起刪。
 */
class RecordOptionBuyBackUseCase @Inject constructor(
    private val recordFuturesTransfer: RecordFuturesCashTransferUseCase,
    private val deleteFuturesTransfer: DeleteFuturesCashTransferUseCase,
    private val transferRepository: OptionIncomeTransferRepository
) {

    /**
     * @param cashAccountId 期貨出金要進的現金帳戶；還沒選是 null。不連動期貨出金時不看
     * @param withFuturesWithdrawal 要不要同時記期貨出金（預設要，和記錄可花一樣）
     * @throws HedgeInputException 輸入不合法，或任一邊寫入失敗
     */
    suspend operator fun invoke(
        date: LocalDate,
        amount: Long,
        cashAccountId: Long?,
        note: String,
        withFuturesWithdrawal: Boolean = true
    ): Long {
        if (amount <= 0L) throw HedgeInputException("金額要大於 0")
        val transfer = OptionIncomeTransfer(
            date = date,
            kind = OptionIncomeTransferKind.BUY_BACK,
            amount = amount,
            note = note.trim()
        )
        if (!withFuturesWithdrawal) return transferRepository.add(transfer)

        val accountId = cashAccountId ?: throw HedgeInputException("請選買回的錢要進哪個現金帳戶")

        val futuresId = recordFuturesTransfer(
            date = date,
            direction = FuturesCashTransferDirection.WITHDRAW,
            amount = amount,
            cashAccountId = accountId,
            note = AddOptionIncomeTransferUseCase.futuresNote(transfer),
            isShortProfit = false
        )
        return try {
            transferRepository.add(transfer.copy(futuresTransferId = futuresId))
        } catch (e: CancellationException) {
            deleteFuturesTransfer(futuresId)
            throw e
        } catch (e: Exception) {
            deleteFuturesTransfer(futuresId)
            throw HedgeInputException("記錄買回失敗，已取消那筆期貨出金：${e.message ?: e.javaClass.simpleName}")
        }
    }
}
