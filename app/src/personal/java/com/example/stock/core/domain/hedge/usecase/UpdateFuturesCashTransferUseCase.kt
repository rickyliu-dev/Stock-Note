package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.CoreCashTransferWriter
import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.datetime.LocalDate

/**
 * 修改一筆期貨出入金（卡 56 已確認 2）：核心那筆的金額、日期、帳戶、備註一起改。
 * 核心那筆已不存在時只改 hedge 紀錄。hedge 那筆寫入失敗時把核心那筆改回原值。方向不能改（要改請刪掉重記）。
 */
class UpdateFuturesCashTransferUseCase @Inject constructor(
    private val validator: FuturesCashTransferValidator,
    private val coreWriter: CoreCashTransferWriter,
    private val transferRepository: FuturesCashTransferRepository
) {

    /** @throws HedgeInputException 找不到紀錄、輸入不合法，或寫入失敗 */
    suspend operator fun invoke(id: Long, date: LocalDate, amount: Long, cashAccountId: Long, note: String = "") {
        val old = transferRepository.getById(id) ?: throw HedgeInputException("找不到這筆出入金紀錄")
        validator.checkAmount(amount)
        // 帳戶沒改時不再檢查（之後取消勾選的帳戶，舊紀錄仍可改金額）
        if (cashAccountId != old.cashAccountId) validator.checkAccount(cashAccountId)
        val updated = old.copy(date = date, amount = amount, cashAccountId = cashAccountId, note = note.trim())

        val coreId = old.coreTransactionId
        val coreUpdated = if (coreId != null) {
            try {
                coreWriter.update(coreId, updated.cashAccountId, updated.date, updated.direction, updated.amount, updated.note)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                throw HedgeInputException("修改現金帳戶那筆失敗：${e.message ?: e.javaClass.simpleName}")
            }
        } else {
            false
        }

        try {
            transferRepository.update(updated)
        } catch (e: Exception) {
            if (coreUpdated && coreId != null) {
                coreWriter.update(coreId, old.cashAccountId, old.date, old.direction, old.amount, old.note)
            }
            if (e is CancellationException) throw e
            throw HedgeInputException("修改出入金紀錄失敗，現金帳戶那筆已改回：${e.message ?: e.javaClass.simpleName}")
        }
    }
}
