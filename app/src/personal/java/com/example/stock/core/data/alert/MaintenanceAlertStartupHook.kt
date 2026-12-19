package com.example.stock.core.data.alert

import android.util.Log
import com.example.stock.core.data.ApplicationScope
import com.example.stock.core.domain.AppStartupHook
import com.example.stock.core.domain.alert.MaintenanceAlertPreferences
import com.example.stock.core.domain.alert.MaintenanceAlertScheduler
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * App 啟動時照開關重新排維持率通知的背景檢查（2026-12-19）；已經排過就沿用（KEEP）。
 * 由 MaintenanceAlertModule 用 @IntoSet 放進 Set<AppStartupHook>。
 */
class MaintenanceAlertStartupHook @Inject constructor(
    private val preferences: MaintenanceAlertPreferences,
    private val scheduler: MaintenanceAlertScheduler,
    @ApplicationScope private val scope: CoroutineScope
) : AppStartupHook {

    override fun onAppStart() {
        scope.launch {
            try {
                scheduler.apply(preferences.settingsFlow.first())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("MaintenanceAlert", "排維持率通知失敗", e)
            }
        }
    }
}
