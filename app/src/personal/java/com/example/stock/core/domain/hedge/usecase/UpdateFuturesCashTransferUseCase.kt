package com.example.stock.core.domain.hedge.usecase

import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import com.example.stock.core.domain.hedge.model.HedgeInputException
import com.example.stock.core.domain.hedge.repository.CoreCashTransferWriter
import com.example.stock.core.domain.hedge.repository.FuturesCashTransferRepository
import com.example.stock.core.domain.hedge.repository.OptionIncomeTransferRepository
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.datetime.LocalDate

/**
 * 修改一筆期貨出入金（卡 56 已確認 2）：核心那筆的金額、日期、帳戶、備註一起改。
 * 核心那筆已不存在時只改 hedge 紀錄。hedge 那筆寫入失敗時把核心那筆改回原值。方向不能改（要改請刪掉重記）。
 *
 * 空單取利出金（說明書 v0.11）：本來就是空單取利的用記錄當時的 X 重新拆分（2026-12-23：規則改 X 不溯及既往），
 * 這次才改成空單取利的用現在的 X；核心那筆改成出金扣掉獎勵的金額。
 * 回現金帳戶的金額變成 0（X = 100）時刪掉核心那筆；原本沒有核心那筆、現在要回現金時新增一筆。
 *
 * 這筆是收租可花／撥捐款連動的出金時（2026-12-16），收租那筆的日期、金額跟著改。
 * 只記期貨出金、沒有現金帳戶的那種，只改日期、金額、備註，帳戶和空單取利不管。
 */
class UpdateFuturesCashTransferUseCase @Inject constructor(
    private val validator: FuturesCashTransferValidator,
    private val coreWriter: CoreCashTransferWriter,
    private val transferRepository: FuturesCashTransferRepository,
    private val previewSplit: PreviewShortProfitRewardUseCase,
    private val optionTransferRepository: OptionIncomeTransferRepository
) {

    /**
     * @param isShortProfit 是不是空單取利出金；null 代表維持原本的設定
     * @throws HedgeInputException 找不到紀錄、輸入不合法，或寫入失敗
     */
    suspend operator fun invoke(
        id: Long,
        date: LocalDate,
        amount: Long,
        cashAccountId: Long,
        note: String = "",
        isShortProfit: Boolean? = null
    ) {
        val old = transferRepository.getById(id) ?: throw HedgeInputException("找不到這筆出入金紀錄")
        validator.checkAmount(amount)
        if (!old.hasCashLeg) {
            val updated = old.copy(date = date, amount = amount, note = note.trim(), rewardAmount = 0L, rewardPct = null)
            saveHedge(updated)
            syncLinkedOptionTransfers(updated)
            return
        }
        // 帳戶沒改時不再檢查（之後取消勾選的帳戶，舊紀錄仍可改金額）
        if (cashAccountId != old.cashAccountId) validator.checkAccount(cashAccountId)
        val recordedPct = old.rewardPct.takeIf { old.isShortProfit }
        val split = previewSplit(old.direction, amount, isShortProfit ?: old.isShortProfit, recordedPct)
        val updated = old.copy(
            date = date,
            amount = amount,
            cashAccountId = cashAccountId,
            note = note.trim(),
            rewardAmount = split?.reward ?: 0L,
            rewardPct = split?.pct
        )

        val coreId = old.coreTransactionId
        when {
            coreId != null && updated.cashAmount > 0L -> updateWithCore(old, updated, coreId)
            coreId != null -> removeCore(old, updated, coreId)
            updated.cashAmount > 0L -> addCore(updated)
            else -> saveHedge(updated)
        }
        syncLinkedOptionTransfers(updated)
    }

    /** 收租那筆跟著改日期、金額；出金這邊已經存好，失敗時只回報 */
    private suspend fun syncLinkedOptionTransfers(updated: FuturesCashTransfer) {
        try {
            optionTransferRepository.getByFuturesTransferId(updated.id)
                .filter { it.date != updated.date || it.amount != updated.amount }
                .forEach { optionTransferRepository.update(it.copy(date = updated.date, amount = updated.amount)) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw HedgeInputException("出入金已修改，但連動的收租那筆沒有跟著改：${e.message ?: e.javaClass.simpleName}")
        }
    }

    /** 一般情況：核心那筆一起改，hedge 失敗時改回原值 */
    private suspend fun updateWithCore(old: FuturesCashTransfer, updated: FuturesCashTransfer, coreId: Long) {
        val coreUpdated = try {
            coreWriter.update(coreId, updated.cashAccountId, updated.date, updated.direction, updated.cashAmount, updated.note)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw HedgeInputException("修改現金帳戶那筆失敗：${e.message ?: e.javaClass.simpleName}")
        }

        try {
            transferRepository.update(updated)
        } catch (e: Exception) {
            if (coreUpdated) {
                coreWriter.update(coreId, old.cashAccountId, old.date, old.direction, old.cashAmount, old.note)
            }
            if (e is CancellationException) throw e
            throw HedgeInputException("修改出入金紀錄失敗，現金帳戶那筆已改回：${e.message ?: e.javaClass.simpleName}")
        }
    }

    /** 全部進獎勵帳戶：先改 hedge（不再指向核心那筆），成功後刪核心那筆；刪除失敗時 hedge 改回原值 */
    private suspend fun removeCore(old: FuturesCashTransfer, updated: FuturesCashTransfer, coreId: Long) {
        saveHedge(updated.copy(coreTransactionId = null))
        try {
            coreWriter.delete(coreId)
        } catch (e: Exception) {
            transferRepository.update(old)
            if (e is CancellationException) throw e
            throw HedgeInputException("刪除現金帳戶那筆失敗，紀錄已改回：${e.message ?: e.javaClass.simpleName}")
        }
    }

    /** 原本沒有核心那筆（全部進獎勵帳戶），現在要回現金：先新增核心那筆，hedge 失敗時刪掉 */
    private suspend fun addCore(updated: FuturesCashTransfer) {
        val coreId = try {
            coreWriter.insert(updated.cashAccountId, updated.date, updated.direction, updated.cashAmount, updated.note)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw HedgeInputException("寫入現金帳戶失敗：${e.message ?: e.javaClass.simpleName}")
        }
        try {
            transferRepository.update(updated.copy(coreTransactionId = coreId))
        } catch (e: Exception) {
            coreWriter.delete(coreId)
            if (e is CancellationException) throw e
            throw HedgeInputException("修改出入金紀錄失敗，已取消現金帳戶那筆：${e.message ?: e.javaClass.simpleName}")
        }
    }

    private suspend fun saveHedge(updated: FuturesCashTransfer) {
        try {
            transferRepository.update(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw HedgeInputException("修改出入金紀錄失敗：${e.message ?: e.javaClass.simpleName}")
        }
    }
}
