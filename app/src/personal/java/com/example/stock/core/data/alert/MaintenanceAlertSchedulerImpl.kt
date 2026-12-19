package com.example.stock.core.data.alert

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.stock.core.domain.alert.MaintenanceAlertScheduler
import com.example.stock.core.domain.alert.MaintenanceAlertSettings
import com.example.stock.core.domain.widget.AssetWidgetUpdater
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 背景更新的排程（2026-12-19）：維持率通知有開、或桌面上有小工具，就每 30 分鐘跑一次 [MaintenanceAlertWorker]（要有網路），
 * 都沒有就取消。
 * 手機省電模式下系統可能延後，所以不是準時每 30 分鐘。
 */
@Singleton
class MaintenanceAlertSchedulerImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val widgetUpdater: AssetWidgetUpdater
) : MaintenanceAlertScheduler {

    override fun apply(settings: MaintenanceAlertSettings) {
        val workManager = WorkManager.getInstance(context)
        if (!settings.anyEnabled && !widgetUpdater.hasWidgets()) {
            workManager.cancelUniqueWork(WORK_NAME)
            return
        }
        val request = PeriodicWorkRequestBuilder<MaintenanceAlertWorker>(INTERVAL_MINUTES, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        // 已經排過就沿用，不會每次打開 App 都重設時間
        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    private companion object {
        const val WORK_NAME = "maintenance_alert_check"
        const val INTERVAL_MINUTES = 30L
    }
}
