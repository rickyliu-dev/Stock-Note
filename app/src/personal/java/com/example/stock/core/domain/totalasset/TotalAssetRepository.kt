package com.example.stock.core.domain.totalasset

import kotlinx.coroutines.flow.Flow

/** 整體資產每日紀錄與帳戶選擇（2026-12-18），存在避險資料庫 */
interface TotalAssetRepository {

    /** 全部紀錄，由舊到新 */
    fun observeSnapshots(): Flow<List<TotalAssetSnapshot>>

    /** 同一天再存就覆蓋 */
    suspend fun save(snapshot: TotalAssetSnapshot)

    /** 選的帳戶 id；null 代表還沒選過（預設全部新台幣帳戶） */
    fun observeSelectedAccountIds(): Flow<Set<Long>?>

    suspend fun setSelectedAccountIds(ids: Set<Long>?)
}
