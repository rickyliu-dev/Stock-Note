package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.FuturesCashTransfer
import kotlinx.coroutines.flow.Flow

/** 期貨出入金紀錄（卡 56，hedge.db 的 futures_cash_transfer） */
interface FuturesCashTransferRepository {

    /** 最新的在最前面（日期、id 由大到小） */
    fun observeAll(): Flow<List<FuturesCashTransfer>>

    suspend fun getById(id: Long): FuturesCashTransfer?

    suspend fun add(transfer: FuturesCashTransfer): Long

    suspend fun update(transfer: FuturesCashTransfer)

    suspend fun delete(id: Long)
}
