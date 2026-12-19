package com.example.stock

import android.app.Application
import android.util.Log
import com.example.stock.core.domain.AppStartupHook
import com.example.stock.core.util.AssetBackfillScheduler
import com.example.stock.core.util.RestoreRecovery
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent

@HiltAndroidApp
class StockApplication : Application(), Configuration.Provider {

    // 透過 EntryPoint 取得 HiltWorkerFactory，讓 WorkManager 建立的 Worker 也能使用 Hilt 注入
    // (不用 @Inject 欄位：目前的 Hilt 2.51.1 讀不到 Kotlin 2.1 編譯出的欄位資訊，會編譯失敗)
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WorkerFactoryEntryPoint {
        fun workerFactory(): HiltWorkerFactory
        fun assetBackfillScheduler(): AssetBackfillScheduler
        fun appStartupHooks(): Set<@JvmSuppressWildcards AppStartupHook>
    }

    override fun onCreate() {
        // 必須在 super.onCreate()（Hilt 注入、建立資料庫）之前：收尾上次中斷的還原
        try {
            getDatabasePath(RESTORE_PROBE_DATABASE).parentFile?.let { RestoreRecovery.recover(it) }
        } catch (e: Exception) {
            Log.e("StockApplication", "還原修復失敗，下次啟動再試", e)
        }
        super.onCreate()
        // 每天 20:30 以後用歷史收盤補齊資產走勢缺少的日子（卡 A3）
        try {
            EntryPointAccessors.fromApplication(this, WorkerFactoryEntryPoint::class.java)
                .assetBackfillScheduler().scheduleDaily()
        } catch (e: Exception) {
            Log.e("StockApplication", "排程資產走勢補缺日失敗", e)
        }
        // 2026-12-19：flavor 自己的啟動工作（personal：維持率通知的背景檢查）
        try {
            EntryPointAccessors.fromApplication(this, WorkerFactoryEntryPoint::class.java)
                .appStartupHooks().forEach { it.onAppStart() }
        } catch (e: Exception) {
            Log.e("StockApplication", "啟動工作失敗", e)
        }
    }

    private companion object {
        /** 只用來取得 databases 資料夾，所有資料庫都在同一個資料夾 */
        const val RESTORE_PROBE_DATABASE = "stock_database"
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(
                EntryPointAccessors.fromApplication(this, WorkerFactoryEntryPoint::class.java).workerFactory()
            )
            .build()
}
