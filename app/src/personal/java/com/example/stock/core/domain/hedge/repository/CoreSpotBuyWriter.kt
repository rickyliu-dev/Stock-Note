package com.example.stock.core.domain.hedge.repository

import kotlinx.coroutines.flow.Flow

/**
 * 舊的收租買回紀錄連著的核心現貨買進（卡 57，2026-12-14～12-16 記的）。實作在 core/data/hedge，包住核心既有的 TransactionRepository。
 * 2026-12-17 起買回改記期貨出金進現金帳戶，不再新增核心的買進；這裡只留舊紀錄刪除連動和「已不存在」的判斷。
 */
interface CoreSpotBuyWriter {

    /** 刪除核心那筆；已經不存在時不報錯 */
    suspend fun delete(coreTransactionId: Long)

    /** 核心目前所有交易的 id（判斷「核心那筆已不存在」） */
    fun observeExistingTransactionIds(): Flow<Set<Long>>
}
