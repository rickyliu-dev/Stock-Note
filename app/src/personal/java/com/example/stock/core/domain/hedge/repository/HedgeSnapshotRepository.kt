package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.HedgeSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

/** 避險週快照的存取介面 */
interface HedgeSnapshotRepository {

    /** 全部快照，最新的在最前面 */
    fun observeAll(): Flow<List<HedgeSnapshot>>

    /** 以日期為鍵，同一天再存就覆蓋 */
    suspend fun save(snapshot: HedgeSnapshot)

    suspend fun delete(date: LocalDate)
}
