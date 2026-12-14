package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.calc.OptionBuyBackCalculator
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.model.OptionBuyBackInput
import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import com.example.stock.core.domain.hedge.model.OptionIncomeTransferKind
import com.example.stock.core.domain.hedge.repository.CoreSpotBuyWriter
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException

/**
 * 記錄一筆收租買回現貨（卡 57，2026-12-14）：只要記一次。照卡 56 出入金的做法，
 * 先寫核心那個帳戶的現貨買進，成功後再寫收租的買回紀錄（記下核心交易 id）；
 * 收租那筆失敗時把剛寫的核心那筆刪掉再回報錯誤，不留半筆。
 */
class RecordOptionBuyBackUseCase @Inject constructor(
    private val coreWriter: CoreSpotBuyWriter,
    private val transferRepository: OptionIncomeTransferRepository
) {

    /** @throws HedgeInputException 輸入不合法，或任一邊寫入失敗 */
    suspend operator fun invoke(input: OptionBuyBackInput): Long {
        if (input.symbol.isBlank()) throw HedgeInputException("請選要買回的標的")
        if (input.priceTimes100 <= 0L) throw HedgeInputException("成交價要大於 0")
        if (input.shares <= 0L) throw HedgeInputException("股數要大於 0")
        if (input.shares > Int.MAX_VALUE) throw HedgeInputException("股數太大")
        if (input.fee != null && input.fee < 0L) throw HedgeInputException("手續費不能是負數")

        val fee = input.fee ?: coreWriter.estimateFee(input.symbol, input.priceTimes100, input.shares)
        val total = OptionBuyBackCalculator.total(input.priceTimes100, input.shares, fee)
        val note = input.note.trim()
        val coreNote = if (note.isEmpty()) CORE_NOTE else "$CORE_NOTE：$note"

        val coreId = try {
            coreWriter.insert(
                accountId = input.accountId,
                date = input.date,
                symbol = input.symbol,
                name = input.name.ifBlank { input.symbol },
                priceTimes100 = input.priceTimes100,
                shares = input.shares,
                fee = fee,
                total = total,
                note = coreNote
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw HedgeInputException("寫入現貨買進失敗：${e.message ?: e.javaClass.simpleName}")
        }

        return try {
            transferRepository.add(
                OptionIncomeTransfer(
                    date = input.date,
                    kind = OptionIncomeTransferKind.BUY_BACK,
                    amount = total,
                    note = note,
                    coreTransactionId = coreId
                )
            )
        } catch (e: CancellationException) {
            coreWriter.delete(coreId)
            throw e
        } catch (e: Exception) {
            coreWriter.delete(coreId)
            throw HedgeInputException("記錄買回失敗，已取消現貨那筆買進：${e.message ?: e.javaClass.simpleName}")
        }
    }

    companion object {
        /** 核心那筆買進的備註開頭，看得出是收租買回 */
        const val CORE_NOTE = "選擇權收租買回"
    }
}
