package com.example.stock.core.domain.hedge.repository

import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/**
 * 在核心帳戶寫入一筆現貨買進（卡 57 收租買回）。實作在 core/data/hedge，包住核心既有的 TransactionRepository，核心不改。
 * 欄位和使用者在核心手動新增買進時一樣（AddTransactionViewModel）。
 */
interface CoreSpotBuyWriter {

    /** 照核心「台股設定」的手續費率、折扣、最低手續費估手續費（元，四捨五入），和核心新增交易時自動帶入的一樣 */
    suspend fun estimateFee(symbol: String, priceTimes100: Long, shares: Long): Long

    /**
     * 新增核心那筆買進，回傳核心交易 id。
     *
     * @param total 成交金額 ＋ 手續費（元），存進核心的總額
     */
    suspend fun insert(
        accountId: Long,
        date: LocalDate,
        symbol: String,
        name: String,
        priceTimes100: Long,
        shares: Long,
        fee: Long,
        total: Long,
        note: String
    ): Long

    /** 刪除核心那筆；已經不存在時不報錯 */
    suspend fun delete(coreTransactionId: Long)

    /** 核心目前所有交易的 id（判斷「核心那筆已不存在」） */
    fun observeExistingTransactionIds(): Flow<Set<Long>>
}
