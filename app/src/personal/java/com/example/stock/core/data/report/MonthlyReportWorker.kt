package com.example.stock.core.data.report

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.stock.core.domain.totalasset.report.CheckMonthlyReportNotificationUseCase
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException

/** 每天背景檢查一次要不要推上個月的月報（2026-12-19，由 MonthlyReportScheduler 排程） */
@HiltWorker
class MonthlyReportWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val checkMonthlyReport: CheckMonthlyReportNotificationUseCase
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val result = checkMonthlyReport()
            Log.d(TAG, "月報檢查：$result")
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 失敗不重試：明天還會再檢查，打開 App 時也會
            Log.w(TAG, "月報檢查失敗", e)
            Result.success()
        }
    }

    private companion object {
        const val TAG = "MonthlyReportWorker"
    }
}
