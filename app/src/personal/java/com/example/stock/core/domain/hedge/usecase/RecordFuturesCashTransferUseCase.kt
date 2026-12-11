package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.CoreCashTransferWriter
import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.datetime.LocalDate

/**
 * 記錄一筆期貨出入金（卡 56 已確認 1）：先寫核心那筆，成功後再寫 hedge 紀錄（記下核心交易 id）。
 * hedge 那筆失敗時把剛寫的核心那筆刪掉再回報錯誤，不留半筆。
 */
class RecordFuturesCashTransferUseCase @Inject constructor(
    private val validator: FuturesCashTransferValidator,
    private val coreWriter: CoreCashTransferWriter,
    private val transferRepository: FuturesCashTransferRepository
) {

    /** @throws HedgeInputException 輸入不合法，或任一邊寫入失敗 */
    suspend operator fun invoke(
        date: LocalDate,
        direction: FuturesCashTransferDirection,
        amount: Long,
        cashAccountId: Long,
        note: String = ""
    ): Long {
        validator.checkAmount(amount)
        validator.checkAccount(cashAccountId)
        val trimmedNote = note.trim()

        val coreId = try {
            coreWriter.insert(cashAccountId, date, direction, amount, trimmedNote)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw HedgeInputException("寫入現金帳戶失敗：${e.message ?: e.javaClass.simpleName}")
        }

        return try {
            transferRepository.add(
                FuturesCashTransfer(
                    date = date,
                    direction = direction,
                    amount = amount,
                    cashAccountId = cashAccountId,
                    coreTransactionId = coreId,
                    note = trimmedNote
                )
            )
        } catch (e: CancellationException) {
            coreWriter.delete(coreId)
            throw e
        } catch (e: Exception) {
            coreWriter.delete(coreId)
            throw HedgeInputException("記錄出入金失敗，已取消現金帳戶那筆：${e.message ?: e.javaClass.simpleName}")
        }
    }
}
