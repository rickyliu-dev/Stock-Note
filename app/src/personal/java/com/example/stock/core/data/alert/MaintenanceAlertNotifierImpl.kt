package com.example.stock.core.data.alert

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.stock.R
import com.example.stock.core.domain.alert.HedgeAlertZone
import com.example.stock.core.domain.alert.MaintenanceAlert
import com.example.stock.core.domain.alert.MaintenanceAlertNotifier
import com.example.stock.core.domain.debt.PledgeAlertLevel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 維持率通知（2026-12-19）：一個「維持率提醒」頻道，期貨一則、每筆質押（整合算的是每家公司）各一則（同一則會被新的取代）。
 * 點通知打開 App。沒有通知權限時（Android 13 以上）不推，也不報錯。
 */
@Singleton
class MaintenanceAlertNotifierImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : MaintenanceAlertNotifier {

    override fun notify(alerts: List<MaintenanceAlert>) {
        if (!canPost(context)) return
        ensureChannel(context)
        val manager = NotificationManagerCompat.from(context)
        alerts.forEach { alert ->
            val (id, title, text) = content(alert)
            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_maintenance_alert)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(openAppIntent())
                .setAutoCancel(true)
                .build()
            try {
                manager.notify(id, notification)
            } catch (e: SecurityException) {
                // 權限在檢查後被關掉：不推
            }
        }
    }

    override fun notifyTest(): Boolean {
        if (!canPost(context)) return false
        ensureChannel(context)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_maintenance_alert)
            .setContentTitle("維持率通知測試")
            .setContentText("看到這則就代表通知可以正常收到。")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, notification)
            true
        } catch (e: SecurityException) {
            false
        }
    }

    private fun content(alert: MaintenanceAlert): Triple<Int, String, String> = when (alert) {
        is MaintenanceAlert.Hedge -> {
            val ratio = percent(alert.ratioPct)
            when (alert.zone) {
                HedgeAlertZone.LOW -> Triple(
                    HEDGE_NOTIFICATION_ID,
                    "期貨維持率跌破 ${alert.lowPct}%",
                    "估算維持率 $ratio，低於維持率下限 ${alert.lowPct}%，打開避險頁看要補多少。估算只當參考，以期貨商為準。"
                )
                HedgeAlertZone.HIGH -> Triple(
                    HEDGE_NOTIFICATION_ID,
                    "期貨維持率達到出金門檻 ${alert.highPct}%",
                    "估算維持率 $ratio，達到出金門檻 ${alert.highPct}%，可以輸入本週維持率看能出金多少。估算只當參考，以期貨商為準。"
                )
                HedgeAlertZone.NORMAL -> Triple(HEDGE_NOTIFICATION_ID, "期貨維持率", "估算維持率 $ratio")
            }
        }
        is MaintenanceAlert.Pledge -> {
            val ratio = percent(alert.ratioPct)
            val id = PLEDGE_NOTIFICATION_BASE + (alert.debtId % PLEDGE_NOTIFICATION_RANGE).toInt()
            val subject = if (alert.combinedCount > 1) {
                "${alert.combinedCount} 筆整合（${alert.symbol}）質押維持率"
            } else {
                "${alert.symbol} 質押維持率"
            }
            val missing = if (alert.missingStockCount > 0) {
                "有 ${alert.missingStockCount} 筆沒填質押股票，股票當 0 算，實際可能比較高。"
            } else {
                ""
            }
            when (alert.level) {
                PledgeAlertLevel.TOP_UP -> Triple(
                    id,
                    "質押「${alert.name}」維持率 $ratio，要先補錢",
                    "$subject $ratio，低於補錢線 ${alert.linePct}%。${missing}一般券商 130% 追繳，實際以券商為準。"
                )
                else -> Triple(
                    id,
                    "質押「${alert.name}」維持率 $ratio，注意",
                    "$subject $ratio，低於注意線 ${alert.linePct}%。${missing}實際以券商為準。"
                )
            }
        }
    }

    private fun openAppIntent(): PendingIntent? {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            ?: return null
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_ID = "maintenance_alerts"
        private const val HEDGE_NOTIFICATION_ID = 2001
        private const val TEST_NOTIFICATION_ID = 2000
        private const val PLEDGE_NOTIFICATION_BASE = 3000
        private const val PLEDGE_NOTIFICATION_RANGE = 1000L

        private fun percent(value: Double): String = String.format(Locale.US, "%.1f%%", value)

        /** Android 13 以上要使用者允許通知；以下一律可以 */
        fun canPost(context: Context): Boolean =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED

        fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) != null) return
            val channel = NotificationChannel(CHANNEL_ID, "維持率提醒", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "期貨估算維持率、質押維持率跨過你設的線時通知"
            }
            manager.createNotificationChannel(channel)
        }
    }
}
