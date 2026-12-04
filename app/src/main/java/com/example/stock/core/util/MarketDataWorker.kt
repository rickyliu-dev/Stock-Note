package com.example.stock.core.util

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.stock.core.domain.asset.BackfillAssetSnapshotsUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException

/**
 * 用後端歷史收盤補齊資產走勢缺少的交易日（卡 A3），由 [AssetBackfillScheduler] 排程。
 * - 每天定期：所有帳戶，每個帳戶最多 60 天
 * - 清除走勢後立即補回：指定帳戶、不設上限，進度用 setProgress 回報
 * 被系統中途停止（例如超過 10 分鐘）時 WorkManager 會重新排程；已寫入的點會略過，從斷點接著補。
 */
@HiltWorker
class MarketDataWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val backfill: BackfillAssetSnapshotsUseCase
) : CoroutineWorker(appContext, params) {

    companion object {
        private const val TAG = "MarketDataWorker"
        const val KEY_ACCOUNT_ID = "account_id"
        const val KEY_UNLIMITED = "unlimited"
        const val KEY_DONE = "done"
        const val KEY_TOTAL = "total"
        private const val MAX_RETRIES = 3
    }

    override suspend fun doWork(): Result {
        val accountId = inputData.getLong(KEY_ACCOUNT_ID, -1L).takeIf { it >= 0 }
        val unlimited = inputData.getBoolean(KEY_UNLIMITED, false)
        return try {
            var lastReported = -1
            val written = backfill(
                accountId = accountId,
                limitPerAccount = if (unlimited) null else BackfillAssetSnapshotsUseCase.DAILY_LIMIT,
                onProgress = { done, total ->
                    // 每 1% 或最後一筆才回報，避免太頻繁寫入 WorkManager 資料庫
                    val step = maxOf(1, total / 100)
                    if (done == total || done - lastReported >= step) {
                        lastReported = done
                        setProgress(workDataOf(KEY_DONE to done, KEY_TOTAL to total))
                    }
                }
            )
            Log.d(TAG, "資產走勢補缺日完成，寫入 $written 天")
            Result.success(workDataOf(KEY_DONE to written))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 網路、格式或 schema 不符：交給 WorkManager 退避重試，不自己寫迴圈
            Log.w(TAG, "資產走勢補缺日失敗（第 ${runAttemptCount + 1} 次）", e)
            if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }
    }
}
