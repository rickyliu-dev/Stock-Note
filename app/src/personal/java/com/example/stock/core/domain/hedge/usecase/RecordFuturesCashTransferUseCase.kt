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
 *
 * 空單取利出金（說明書 v0.11）：出金的 X% 記在這筆的 rewardAmount（獎勵帳戶），核心現金帳戶只入金其餘的部分；
 * 用的 X 也記在這筆（rewardPct），之後規則改 X 不影響它。X = 100 時整筆進獎勵帳戶，不寫核心那筆。
 *
 * [withdrawalOnly]：只記期貨出金，不記進任何現金帳戶（收租可花／撥捐款連動的出金，2026-12-16）。
 */
class RecordFuturesCashTransferUseCase @Inject constructor(
    private val validator: FuturesCashTransferValidator,
    private val coreWriter: CoreCashTransferWriter,
    private val transferRepository: FuturesCashTransferRepository,
    private val previewSplit: PreviewShortProfitRewardUseCase
) {

    /**
     * @param isShortProfit 是不是空單取利出金；只有出金（[FuturesCashTransferDirection.WITHDRAW]）才拆分
     * @throws HedgeInputException 輸入不合法，或任一邊寫入失敗
     */
    suspend operator fun invoke(
        date: LocalDate,
        direction: FuturesCashTransferDirection,
        amount: Long,
        cashAccountId: Long,
        note: String = "",
        isShortProfit: Boolean = false
    ): Long {
        validator.checkAmount(amount)
        validator.checkAccount(cashAccountId)
        val trimmedNote = note.trim()
        val split = previewSplit(direction, amount, isShortProfit)
        val reward = split?.reward ?: 0L
        val cashAmount = amount - reward

        val coreId = if (cashAmount > 0L) {
            try {
                coreWriter.insert(cashAccountId, date, direction, cashAmount, trimmedNote)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw HedgeInputException("寫入現金帳戶失敗：${e.message ?: e.javaClass.simpleName}")
            }
        } else {
            null
        }

        return try {
            transferRepository.add(
                FuturesCashTransfer(
                    date = date,
                    direction = direction,
                    amount = amount,
                    cashAccountId = cashAccountId,
                    coreTransactionId = coreId,
                    note = trimmedNote,
                    rewardAmount = reward,
                    rewardPct = split?.pct
                )
            )
        } catch (e: CancellationException) {
            coreId?.let { coreWriter.delete(it) }
            throw e
        } catch (e: Exception) {
            coreId?.let { coreWriter.delete(it) }
            throw HedgeInputException("記錄出入金失敗，已取消現金帳戶那筆：${e.message ?: e.javaClass.simpleName}")
        }
    }

    /**
     * 只記一筆一般期貨出金，不記進任何現金帳戶、不拆獎勵；錢由使用者自己從期貨提領、在自己的記帳軟體轉帳。
     *
     * @throws HedgeInputException 金額不合法，或寫入失敗
     */
    suspend fun withdrawalOnly(date: LocalDate, amount: Long, note: String = ""): Long {
        validator.checkAmount(amount)
        return try {
            transferRepository.add(
                FuturesCashTransfer(
                    date = date,
                    direction = FuturesCashTransferDirection.WITHDRAW,
                    amount = amount,
                    cashAccountId = FuturesCashTransfer.NO_CASH_ACCOUNT,
                    coreTransactionId = null,
                    note = note.trim()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw HedgeInputException("記錄期貨出金失敗：${e.message ?: e.javaClass.simpleName}")
        }
    }
}
