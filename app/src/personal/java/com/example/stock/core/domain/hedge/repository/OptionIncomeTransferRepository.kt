package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import kotlinx.coroutines.flow.Flow

/** 收租錢的去處紀錄：可花／買回現貨／捐款（卡 57，hedge.db 的 option_income_transfer） */
interface OptionIncomeTransferRepository {

    fun observeAll(): Flow<List<OptionIncomeTransfer>>

    suspend fun getById(id: Long): OptionIncomeTransfer?

    suspend fun add(transfer: OptionIncomeTransfer): Long

    /** 連動這筆期貨出金的紀錄（正常最多一筆） */
    suspend fun getByFuturesTransferId(futuresTransferId: Long): List<OptionIncomeTransfer>

    suspend fun update(transfer: OptionIncomeTransfer)

    suspend fun delete(id: Long)
}
