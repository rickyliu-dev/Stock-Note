package com.example.stock.core.data.hedge

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class FuturesPositionDao {

    @Query("SELECT * FROM futures_position ORDER BY contractMonth, openDate, id")
    abstract fun observeAll(): Flow<List<FuturesPositionEntity>>

    @Query("SELECT * FROM futures_position WHERE id = :id")
    abstract suspend fun getById(id: Long): FuturesPositionEntity?

    @Query("SELECT COUNT(*) FROM futures_position WHERE contractCode = :contractCode")
    abstract suspend fun countByContract(contractCode: String): Int

    @Insert
    abstract suspend fun insert(position: FuturesPositionEntity): Long

    @Update
    abstract suspend fun update(position: FuturesPositionEntity)

    @Query("DELETE FROM futures_position WHERE id = :id")
    abstract suspend fun deleteById(id: Long)

    /** 部分平倉：原本那一列改成「已平倉的口數」，另外新增「剩下的口數」一列，兩個動作要嘛都成功、要嘛都不做 */
    @Transaction
    open suspend fun splitClose(closedPart: FuturesPositionEntity, remainingPart: FuturesPositionEntity) {
        update(closedPart)
        insert(remainingPart)
    }
}
