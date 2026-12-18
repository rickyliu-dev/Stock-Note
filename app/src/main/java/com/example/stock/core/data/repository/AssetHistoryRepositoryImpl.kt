package com.example.stock.core.data.repository

import com.example.stock.core.data.model.AssetSnapshotEntity
import com.example.stock.core.data.model.AssetSnapshotMapper
import com.example.stock.core.domain.model.AssetSnapshot
import com.example.stock.core.domain.repository.AssetHistoryRepository
import kotlinx.coroutines.flow.map
import com.example.stock.core.data.model.AssetSnapshotDao
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AssetHistoryRepositoryImpl @Inject constructor(
    private val dao: AssetSnapshotDao
) : AssetHistoryRepository {
    override fun snapshots(accountId: Long): Flow<List<AssetSnapshot>> =
        dao.snapshotsByAccount(accountId).map { list -> list.map(AssetSnapshotMapper::toDomain) }

    override suspend fun record(
        accountId: Long,
        date: LocalDate,
        totalAssets: Double,
        cashBalance: Double,
        investedCapital: Double?
    ) {
        dao.upsert(AssetSnapshotEntity(accountId, date.toString(), totalAssets, cashBalance, investedCapital))
    }

    /** 這個帳戶已經有快照的日期（ISO 字串） */
    override suspend fun existingDates(accountId: Long): Set<String> = dao.datesByAccount(accountId).toSet()

    /** 補缺日寫入：那天已有快照就不覆蓋；有寫入回傳 true（卡 A3） */
    override suspend fun insertIfAbsent(
        accountId: Long,
        date: LocalDate,
        totalAssets: Double,
        cashBalance: Double,
        investedCapital: Double
    ): Boolean = dao.insertIgnore(
        AssetSnapshotEntity(accountId, date.toString(), totalAssets, cashBalance, investedCapital)
    ) != -1L

    /** 清除這個帳戶的全部走勢紀錄（雜項 12）；缺少的日子之後由卡 A3 用歷史收盤補回 */
    override suspend fun clear(accountId: Long) {
        dao.deleteByAccount(accountId)
    }

    override suspend fun clearRange(accountId: Long, from: LocalDate, before: LocalDate) {
        dao.deleteRange(accountId, from.toString(), before.toString())
    }
}
