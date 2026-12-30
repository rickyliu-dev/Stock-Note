package com.example.stock.core.domain.swing.repository

import com.example.stock.core.domain.swing.model.SwingAllocationBucket
import com.example.stock.core.domain.swing.model.SwingDebtRepayment
import com.example.stock.core.domain.swing.model.SwingQuarter
import com.example.stock.core.domain.swing.model.SwingSettings
import com.example.stock.core.domain.swing.model.SwingSettlement
import com.example.stock.core.domain.swing.model.SwingWithdrawalMark
import kotlinx.coroutines.flow.Flow

/** 季結算自己的資料（hedge.db 的 swing_* 表，卡 41） */
interface SwingRepository {

    /** 還沒存過時是 [SwingSettings] 的預設值 */
    fun observeSettings(): Flow<SwingSettings>

    suspend fun saveSettings(settings: SwingSettings)

    /** 依排序；表是空的時候先寫入 [SwingAllocationBucket.DEFAULTS] */
    fun observeBuckets(): Flow<List<SwingAllocationBucket>>

    /** 整份換掉 */
    suspend fun saveBuckets(buckets: List<SwingAllocationBucket>)

    /** 所有帳戶的結算；要某個帳戶的一條用 ofAccount(accountId) */
    fun observeSettlements(): Flow<List<SwingSettlement>>

    /** 新增或修改一季（分配明細一起換掉） */
    suspend fun saveSettlement(settlement: SwingSettlement)

    suspend fun deleteSettlement(accountId: Long, quarter: SwingQuarter)

    /** 所有帳戶的標記 */
    fun observeWithdrawalMarks(): Flow<List<SwingWithdrawalMark>>

    suspend fun findWithdrawalMarks(accountId: Long, quarter: SwingQuarter): List<SwingWithdrawalMark>

    suspend fun addWithdrawalMark(mark: SwingWithdrawalMark)

    suspend fun deleteWithdrawalMarks(accountId: Long, quarter: SwingQuarter)

    /** 償還欠帳（雜項 28），所有帳戶，由舊到新 */
    fun observeDebtRepayments(): Flow<List<SwingDebtRepayment>>

    /** 新增一筆償還，回傳 id（傳入的 id 不用） */
    suspend fun addDebtRepayment(repayment: SwingDebtRepayment): Long

    suspend fun deleteDebtRepayment(id: Long)

    /** 把還沒確認帳戶的舊紀錄（SwingRecordOwner.UNASSIGNED）全部歸給 [accountId]，只改帳戶、不改數字 */
    suspend fun assignLegacyRecords(accountId: Long)
}
