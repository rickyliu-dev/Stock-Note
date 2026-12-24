package com.example.stock.core.data.hedge

import com.example.stock.core.domain.hedge.model.OptionReserveClear
import com.example.stock.core.domain.hedge.repository.OptionReserveClearRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class OptionReserveClearRepositoryImpl @Inject constructor(
    private val dao: OptionReserveClearDao
) : OptionReserveClearRepository {

    override fun observeAll(): Flow<List<OptionReserveClear>> =
        dao.observeAll().map { list ->
            list.map { OptionReserveClear(id = it.id, date = parseStoredDate(it.date), amount = it.amount) }
        }

    override suspend fun add(clear: OptionReserveClear): Long =
        dao.insert(OptionReserveClearEntity(id = clear.id, date = clear.date.toString(), amount = clear.amount))

    override suspend fun delete(id: Long) = dao.deleteById(id)
}
