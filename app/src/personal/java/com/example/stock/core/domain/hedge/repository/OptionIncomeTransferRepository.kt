package com.example.stock.core.domain.hedge.repository

import com.example.stock.core.domain.hedge.model.OptionIncomeTransfer
import kotlinx.coroutines.flow.Flow

/** 收租資金的取利實收／提領／回補紀錄（卡 57，hedge.db 的 option_income_transfer）。只記錄，不寫核心帳戶 */
interface OptionIncomeTransferRepository {

    fun observeAll(): Flow<List<OptionIncomeTransfer>>

    suspend fun add(transfer: OptionIncomeTransfer): Long

    suspend fun delete(id: Long)
}
