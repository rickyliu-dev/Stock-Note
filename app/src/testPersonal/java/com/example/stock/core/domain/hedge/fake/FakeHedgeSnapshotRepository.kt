package com.example.stock.core.domain.hedge.fake

import com.example.stock.core.domain.hedge.model.HedgeSnapshot
import com.example.stock.core.domain.hedge.repository.HedgeSnapshotRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.datetime.LocalDate

/** 和正式的表一樣以日期為鍵：同一天再存就覆蓋 */
class FakeHedgeSnapshotRepository : HedgeSnapshotRepository {
    val snapshots = MutableStateFlow<List<HedgeSnapshot>>(emptyList())

    override fun observeAll(): Flow<List<HedgeSnapshot>> = snapshots

    override suspend fun save(snapshot: HedgeSnapshot) {
        snapshots.value = (snapshots.value.filterNot { it.date == snapshot.date } + snapshot)
            .sortedByDescending { it.date }
    }

    override suspend fun delete(date: LocalDate) {
        snapshots.value = snapshots.value.filterNot { it.date == date }
    }
}
