package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.FuturesCashTransferDirection
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/**
 * 在核心現金帳戶寫入出入金的另一半（卡 56）。實作在 core/data/hedge，包住核心既有的 TransactionRepository，核心不改。
 * [FuturesCashTransferDirection.WITHDRAW]（期貨出金）在核心是「入金」；[FuturesCashTransferDirection.DEPOSIT] 在核心是「出金」。
 */
interface CoreCashTransferWriter {

    /** 新增核心那筆，回傳核心交易 id */
    suspend fun insert(accountId: Long, date: LocalDate, direction: FuturesCashTransferDirection, amount: Long, note: String): Long

    /** 修改核心那筆；那筆已經不存在時回傳 false，什麼都不做 */
    suspend fun update(
        coreTransactionId: Long,
        accountId: Long,
        date: LocalDate,
        direction: FuturesCashTransferDirection,
        amount: Long,
        note: String
    ): Boolean

    /** 刪除核心那筆；已經不存在時不報錯 */
    suspend fun delete(coreTransactionId: Long)

    /** 核心目前所有交易的 id（判斷「核心交易已不存在」） */
    fun observeExistingTransactionIds(): Flow<Set<Long>>
}
