package com.example.stock.core.domain.asset

import com.example.stock.core.domain.model.TransactionItem
import com.example.stock.core.domain.repository.AssetHistoryRepository
import com.example.stock.core.domain.repository.TransactionRepository
import java.util.logging.Level
import java.util.logging.Logger
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.todayIn

/**
 * 首頁寫今天的走勢點，同一天覆蓋成最後一次的數值。
 * 數值如果是用最新的交易算的，當天記的交易就已經反映在走勢上，順便取消它的重算提醒（2027-01-01 使用者決定）。
 */
class RecordTodayAssetSnapshotUseCase @Inject constructor(
    private val assetHistoryRepository: AssetHistoryRepository,
    private val staleRepository: AssetHistoryStaleRepository,
    private val transactionRepository: TransactionRepository,
    private val clock: Clock
) {

    /** @param transactions 算出 [values] 時用的這個帳戶全部交易 */
    suspend operator fun invoke(accountId: Long, values: AssetSnapshotValues, transactions: List<TransactionItem>) {
        // 日期只取一次：跨午夜時點寫在新的一天，昨天的改動照樣提醒
        val date = clock.todayIn(TimeZone.currentSystemDefault())
        // 先讀改動再比對交易，中間又改過的話兩個至少有一個對不上
        val changeId = reminderStep { staleRepository.pendingChangeId(accountId) }
        val upToDate = transactionRepository.transactionsByAccount(accountId).first() == transactions
        assetHistoryRepository.record(
            accountId = accountId,
            date = date,
            totalAssets = values.totalAssets,
            cashBalance = values.cashBalance,
            investedCapital = values.investedCapital
        )
        if (upToDate) reminderStep { staleRepository.onSnapshotRecorded(accountId, date, changeId) }
    }

    /** 只影響提醒，出錯就略過（頂多多提醒一次），不能讓走勢點寫不進去 */
    private suspend fun <T> reminderStep(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logger.log(Level.WARNING, "更新走勢重算提醒失敗", e)
        null
    }

    private companion object {
        val logger: Logger = Logger.getLogger("RecordTodayAssetSnapshot")
    }
}
