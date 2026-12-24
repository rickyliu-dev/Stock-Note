package com.example.stock.core.domain.totalasset

import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/** 整體資產每日紀錄與帳戶選擇（2026-12-18），存在避險資料庫 */
interface TotalAssetRepository {

    /** App 自動存的全部紀錄，由舊到新（不含手動補的） */
    fun observeSnapshots(): Flow<List<TotalAssetSnapshot>>

    /** 同一天再存就覆蓋 */
    suspend fun save(snapshot: TotalAssetSnapshot)

    /**
     * 「重算負債」確認後把那幾天的負債換成新的數字（2026-12-24），一次全改或全不改。
     * 只改 App 自動存的紀錄的負債；期貨、現金、股票和手動紀錄都不動。存的負債已經不是 before 的那天跳過。
     */
    suspend fun updateRecordedDebts(days: List<DebtRecalculationDay>)

    /** 手動補的過去紀錄（2026-12-22），由舊到新 */
    fun observeManualEntries(): Flow<List<TotalAssetManualEntry>>

    /**
     * 存一筆手動紀錄；同一天已經有手動紀錄就覆蓋。
     * @param previousDate 編輯時原本的日期；改了日期時把原本那天的手動紀錄拿掉
     */
    suspend fun saveManualEntry(entry: TotalAssetManualEntry, previousDate: LocalDate? = null)

    /** 刪掉那天的手動紀錄；那天如果有 App 自動存的紀錄，圖會改用它 */
    suspend fun deleteManualEntry(date: LocalDate)

    /** 選的帳戶 id；null 代表還沒選過（預設全部新台幣帳戶） */
    fun observeSelectedAccountIds(): Flow<Set<Long>?>

    suspend fun setSelectedAccountIds(ids: Set<Long>?)
}
