package com.example.stock.core.domain.hedge.repository

/**
 * 舊的收租買回紀錄連著的核心現貨買進（卡 57，2026-12-14～12-16 記的）。實作在 core/data/hedge，包住核心既有的 TransactionRepository。
 * 2026-12-17 起買回改記期貨出金進現金帳戶，不再新增核心的買進；這裡只留舊紀錄的刪除連動。
 */
interface CoreSpotBuyWriter {

    /** 刪除核心那筆；已經不存在時不報錯 */
    suspend fun delete(coreTransactionId: Long)
}
