package com.example.stock.core.domain.repository

import com.example.stock.core.domain.model.AssetSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/** 每日總資產紀錄（資產走勢圖）的存取介面；雜項 26 從實作類別抽出，實作是 core/data 的 AssetHistoryRepositoryImpl */
interface AssetHistoryRepository {

    fun snapshots(accountId: Long): Flow<List<AssetSnapshot>>

    suspend fun record(
        accountId: Long,
        date: LocalDate,
        totalAssets: Double,
        cashBalance: Double,
        investedCapital: Double?
    )

    /** 這個帳戶已經有快照的日期（ISO 字串） */
    suspend fun existingDates(accountId: Long): Set<String>

    /** 補缺日寫入：那天已有快照就不覆蓋；有寫入回傳 true（卡 A3） */
    suspend fun insertIfAbsent(
        accountId: Long,
        date: LocalDate,
        totalAssets: Double,
        cashBalance: Double,
        investedCapital: Double
    ): Boolean

    /** 清除這個帳戶的全部走勢紀錄（雜項 12） */
    suspend fun clear(accountId: Long)

    /**
     * 清除這個帳戶 [from]（含）到 [before]（不含）之間的走勢紀錄，其他的不動；交易改動後重算用（2026-12-18）。
     * [before] 通常是今天：今天的點首頁會用即時報價重寫，不必清。
     */
    suspend fun clearRange(accountId: Long, from: LocalDate, before: LocalDate)
}
