package com.example.stock.core.data.stockmove

import com.example.stock.core.domain.stockmove.StockMoveHook
import com.example.stock.core.domain.stockmove.StockMoveLog
import com.example.stock.core.domain.stockmove.StockMoveLogRepository
import com.example.stock.core.domain.stockmove.StockMoveRecord
import javax.inject.Inject
import kotlin.math.roundToLong

/** 核心移好股票後，記下哪一天移了多少市值（2026-12-30），給波段季結算和整體資產用 */
class StockMoveLogHook @Inject constructor(
    private val repository: StockMoveLogRepository
) : StockMoveHook {

    override suspend fun onMoved(record: StockMoveRecord) {
        repository.add(
            record.items.map { item ->
                StockMoveLog(
                    date = record.date,
                    symbol = item.symbol,
                    name = item.name,
                    sourceAccountId = record.sourceAccountId,
                    targetAccountId = record.targetAccountId,
                    valueOut = item.valueOut.roundToLong(),
                    valueIn = item.valueIn.roundToLong(),
                    transactionIds = item.transactionIds.toSet(),
                    cashEntryIds = item.cashEntryIds.toSet()
                )
            }
        )
    }
}
