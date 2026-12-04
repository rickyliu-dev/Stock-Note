package com.example.stock.core.util

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 資產走勢補缺日的排程（卡 A3）：
 * - 每天台灣時間 20:30 以後跑一次（所有帳戶、每個帳戶最多 60 天）
 * - 清除走勢後立即補回（指定帳戶、不設上限），畫面可看進度、可取消
 */
@Singleton
class AssetBackfillScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val clock: Clock
) {
    companion object {
        private const val DAILY_WORK = "asset_backfill_daily"
        private const val FULL_WORK = "asset_backfill_full"
        private val TAIPEI = TimeZone.of("Asia/Taipei")
        private val RUN_AFTER = LocalTime(20, 30)
    }

    private val workManager get() = WorkManager.getInstance(context)

    private val networkConstraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /** App 啟動時呼叫；已經排過就沿用（KEEP），不會每次重設時間 */
    fun scheduleDaily() {
        val request = PeriodicWorkRequestBuilder<MarketDataWorker>(1, TimeUnit.DAYS)
            .setConstraints(networkConstraints)
            .setInitialDelay(millisUntilNextRun(), TimeUnit.MILLISECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()
        workManager.enqueueUniquePeriodicWork(DAILY_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** 清除走勢後立即補回這個帳戶，不設上限；已有同樣的工作時重新開始 */
    fun startFullBackfill(accountId: Long) {
        val request = OneTimeWorkRequestBuilder<MarketDataWorker>()
            .setConstraints(networkConstraints)
            .setInputData(workDataOf(MarketDataWorker.KEY_ACCOUNT_ID to accountId, MarketDataWorker.KEY_UNLIMITED to true))
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        workManager.enqueueUniqueWork(FULL_WORK, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelFullBackfill() {
        workManager.cancelUniqueWork(FULL_WORK)
    }

    /** 立即補回的狀態，給帳戶管理頁顯示進度 */
    val fullBackfillState: Flow<AssetBackfillState> =
        workManager.getWorkInfosForUniqueWorkFlow(FULL_WORK).map { infos ->
            val info = infos.firstOrNull() ?: return@map AssetBackfillState.Idle
            when (info.state) {
                WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> AssetBackfillState.Waiting
                WorkInfo.State.RUNNING -> AssetBackfillState.Running(
                    done = info.progress.getInt(MarketDataWorker.KEY_DONE, 0),
                    total = info.progress.getInt(MarketDataWorker.KEY_TOTAL, 0)
                )
                WorkInfo.State.SUCCEEDED -> AssetBackfillState.Finished(info.outputData.getInt(MarketDataWorker.KEY_DONE, 0))
                WorkInfo.State.FAILED -> AssetBackfillState.Failed
                WorkInfo.State.CANCELLED -> AssetBackfillState.Idle
            }
        }

    private fun millisUntilNextRun(): Long {
        val now = clock.now()
        val today = now.toLocalDateTime(TAIPEI).date
        var next = LocalDateTime(today, RUN_AFTER).toInstant(TAIPEI)
        if (next <= now) next = LocalDateTime(today.plus(DatePeriod(days = 1)), RUN_AFTER).toInstant(TAIPEI)
        return (next - now).inWholeMilliseconds
    }
}
